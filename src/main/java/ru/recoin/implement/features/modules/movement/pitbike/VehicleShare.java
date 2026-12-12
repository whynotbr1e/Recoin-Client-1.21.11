package ru.recoin.implement.features.modules.movement.pitbike;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import ru.kotopushka.protection.irc.ChatMessage;
import ru.recoin.common.site.SiteService;
import ru.recoin.implement.features.modules.movement.pitbike.GarageFrame.Slot;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Client-thread only. IRC carries garage changes, Minecraft supplies the driver's movement. */
public final class VehicleShare {
    private record Entry(long uid, long expires, GarageFrame frame) {}
    private record Key(long owner, BikeModel model) {}
    private static final Map<Long, Entry> entries = new LinkedHashMap<>();
    private static final Map<Key, PitBikeEntity> visible = new HashMap<>();
    private static ClientWorld world;
    private static int nextId = -1860000;
    private static long lastSend, publishedOwner, nextCheck;
    private static String previous;
    private static CompletableFuture<?> pending;
    private VehicleShare() {}

    private static long identity(MinecraftClient mc, Entity player) {
        String room = mc.getCurrentServerEntry().address.toLowerCase(Locale.ROOT).replaceFirst(":25565$", "")
                + "|" + mc.world.getRegistryKey().getValue() + "|" + player.getUuid();
        return UUID.nameUUIDFromBytes(room.getBytes(StandardCharsets.UTF_8)).getMostSignificantBits();
    }

    public static void publish(MinecraftClient mc, Map<BikeModel, PitBikeEntity> garage, boolean enabled) {
        if (!enabled || garage.isEmpty() || mc.player == null || mc.world == null ||
                mc.getCurrentServerEntry() == null || !SiteService.INSTANCE.ircEnabled()) {
            withdraw();
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextCheck || now - lastSend < 3000 || pending != null && !pending.isDone()) return;
        nextCheck = now + 350;
        long owner = identity(mc, mc.player);
        List<Slot> slots = new ArrayList<>();
        for (PitBikeEntity bike : garage.values()) {
            int flags = bike.visualFlags();
            if ((flags & 1) != 0) {
                slots.add(new Slot(bike.model(), flags, (short)0, (short)0, (short)0, (byte)0));
            } else if (bike.squaredDistanceTo(mc.player) <= 96 * 96) {
                slots.add(new Slot(bike.model(), flags, Slot.coordinate(bike.getX()), Slot.coordinate(bike.getY()),
                        Slot.coordinate(bike.getZ()), (byte)Math.round(bike.getYaw() * 256 / 360)));
            }
        }
        if (slots.isEmpty()) { withdraw(); return; }
        String frame = new GarageFrame(owner, slots).encode();
        if (frame.equals(previous) && now - lastSend < (pending != null && pending.isCompletedExceptionally() ? 15000 : 60000)) return;
        previous = frame;
        lastSend = now;
        publishedOwner = owner;
        pending = SiteService.INSTANCE.request(s -> s.irc.send(frame));
    }

    public static void withdraw() {
        if (previous == null) return;
        previous = null;
        if (SiteService.INSTANCE.ircEnabled()) {
            String clear = new GarageFrame(publishedOwner, List.of()).encode();
            pending = SiteService.INSTANCE.request(s -> s.irc.send(clear));
        }
    }

    public static void accept(ChatMessage message) {
        GarageFrame frame = GarageFrame.parse(message.text());
        long now = System.currentTimeMillis();
        if (frame == null || message.timestamp() < now - 90000 || message.timestamp() > now + 30000) return;
        Entry old = entries.get(frame.owner());
        if (old != null && old.uid != message.uid()) return;
        if (frame.slots().isEmpty()) entries.remove(frame.owner());
        else {
            if (old == null && entries.size() >= 256) entries.remove(entries.keySet().iterator().next());
            entries.put(frame.owner(), new Entry(message.uid(), message.timestamp() + 90000, frame));
        }
    }

    public static void reset() {
        visible.values().forEach(VehicleShare::remove);
        visible.clear();
        entries.clear();
        world = null;
    }

    private static void remove(PitBikeEntity bike) {
        if (world != null && world.getEntityById(bike.getId()) == bike)
            world.removeEntity(bike.getId(), Entity.RemovalReason.DISCARDED);
    }

    public static void tick(MinecraftClient mc) {
        if (!SiteService.INSTANCE.ircEnabled() || mc.world == null || mc.player == null
                || mc.getCurrentServerEntry() == null || mc.getServer() != null) {
            if (world != null) reset();
            return;
        }
        if (world != null && world != mc.world) reset();
        world = mc.world;
        long now = System.currentTimeMillis();
        entries.values().removeIf(e -> e.expires < now);
        if (entries.isEmpty() && visible.isEmpty()) return;
        Set<Key> keep = new HashSet<>();
        for (var player : world.getPlayers()) {
            if (player == mc.player || player.isInvisibleTo(mc.player) || player.isSpectator()
                    || player.squaredDistanceTo(mc.player) > 96 * 96) continue;
            Entry entry = entries.get(identity(mc, player));
            if (entry == null) continue;
            for (Slot slot : entry.frame.slots()) {
                if (keep.size() >= 24) break;
                Vec3d pos = slot.ridden() ? player.getEntityPos() :
                        new Vec3d(Slot.near(slot.x(), player.getX()), Slot.near(slot.y(), player.getY()),
                                Slot.near(slot.z(), player.getZ()));
                if (mc.player.squaredDistanceTo(pos) > 96 * 96 || player.squaredDistanceTo(pos) > 100 * 100) continue;
                Key key = new Key(entry.frame.owner(), slot.model());
                keep.add(key);
                float yaw = slot.ridden() ? player.bodyYaw : slot.heading() * 360f / 256;
                PitBikeEntity bike = visible.get(key);
                if (bike == null || bike.isRemoved()) {
                    bike = new PitBikeEntity(PitBikeRegistry.TYPE, world);
                    bike.setModel(slot.model());
                    while (world.getEntityById(nextId) != null) nextId--;
                    bike.setId(nextId--);
                    bike.showReplica(slot.flags(), pos, yaw);
                    world.addEntity(bike);
                    visible.put(key, bike);
                } else bike.showReplica(slot.flags(), pos, yaw);
            }
        }
        visible.entrySet().removeIf(pair -> {
            if (keep.contains(pair.getKey())) return false;
            remove(pair.getValue());
            return true;
        });
    }
}
