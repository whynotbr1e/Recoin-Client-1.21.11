package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.util.Formatting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.regex.Pattern;

public final class AutoMessage extends Module {
    private static final long KILL_TIMEOUT_MS = 10_000L;
    private static final Pattern FUNSKY_ADDRESS = Pattern.compile("(?:[^.:]+\\.)*funsky\\.ru(?::\\d+)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern DUEL_WORLD = Pattern.compile("duels\\d*(?:_\\d+)?");
    private static final Pattern DUEL_KILL = Pattern.compile(
            "\\[FunSky\\] Игрок ([A-Za-z0-9_]{1,16}) был убит игроком ([A-Za-z0-9_]{1,16})[.!]?");
    private final TextSetting message = new TextSetting("AutoMessage Text", "Hidden AutoMessage text")
            .setText("").setMax(256).hidden();
    private final Map<UUID, RecentAttack> recentAttacks = new HashMap<>();
    private final ArrayBlockingQueue<DeathNotification> pendingDeaths = new ArrayBlockingQueue<>(64);
    private ClientWorld trackedWorld;
    private String lastDuelVictim = "";
    private long lastDuelKill;

    public AutoMessage() {
        super("AutoMessage", ModuleCategory.MISC);
        setup(message);
    }

    public static AutoMessage getInstance() {
        return Instance.get(AutoMessage.class);
    }

    @Override
    public void activate() {
        resetTracking();
    }

    @Override
    public void deactivate() {
        resetTracking();
    }

    private void resetTracking() {
        recentAttacks.clear();
        pendingDeaths.clear();
        lastDuelVictim = "";
        lastDuelKill = 0L;
        trackedWorld = mc.world;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.isPre() || event.isCancelled() || mc.player == null || mc.world == null) return;
        if (trackedWorld != mc.world) resetTracking();
        if (isFunSkyDuel(mc.world, mc.getNetworkHandler())) return;
        if (event.getTarget() instanceof PlayerEntity player && player != mc.player) {
            RecentAttack previous = recentAttacks.get(player.getUuid());
            if (player.isAlive() && (acceptsTarget(player) || previous != null && previous.player() == player)) {
                recentAttacks.put(player.getUuid(), new RecentAttack(player, player.getGameProfile().name(), System.currentTimeMillis()));
            }
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isReceive() || event.isCancelled()) return;
        if (event.getPacket() instanceof GameMessageS2CPacket chat && !chat.overlay()) {
            handleDuelKill(chat);
        } else if (event.getPacket() instanceof EntityStatusS2CPacket status && status.getStatus() == 3) {
            ClientWorld world = mc.world;
            if (world == null) return;
            long receivedAt = System.currentTimeMillis();
            mc.execute(() -> {
                if (!isState() || mc.world != world || trackedWorld != world) return;
                if (status.getEntity(world) instanceof PlayerEntity player && recentAttacks.containsKey(player.getUuid())) {
                    pendingDeaths.offer(new DeathNotification(player.getUuid(), world, receivedAt));
                }
            });
        }
    }

    private void handleDuelKill(GameMessageS2CPacket chat) {
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (!isFunSkyDuel(mc.world, handler)) return;
        String text = Formatting.strip(chat.content().getString());
        if (text == null) return;
        var result = DUEL_KILL.matcher(text.strip());
        if (!result.matches()) return;
        String victim = result.group(1);
        String killer = result.group(2);
        mc.execute(() -> {
            if (!isState() || mc.player == null || mc.getNetworkHandler() != handler
                    || !killer.equalsIgnoreCase(mc.player.getGameProfile().name())
                    || victim.equalsIgnoreCase(killer)) return;
            long now = System.currentTimeMillis();
            if (victim.equalsIgnoreCase(lastDuelVictim) && now - lastDuelKill < 2000L) return;
            lastDuelVictim = victim;
            lastDuelKill = now;
            sendMessage(victim);
        });
    }

    private static boolean isFunSkyDuel(ClientWorld world, ClientPlayNetworkHandler handler) {
        return world != null && handler != null && handler.getServerInfo() != null
                && DUEL_WORLD.matcher(world.getRegistryKey().getValue().getPath()).matches()
                && FUNSKY_ADDRESS.matcher(handler.getServerInfo().address).matches();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || trackedWorld != mc.world) {
            resetTracking();
            return;
        }

        long now = System.currentTimeMillis();
        for (int i = 0; i < 64; i++) {
            DeathNotification death = pendingDeaths.poll();
            if (death == null) break;
            if (death.world() != mc.world) continue;
            RecentAttack attack = recentAttacks.get(death.playerId());
            if (attack != null && death.time() >= attack.time() && death.time() - attack.time() <= KILL_TIMEOUT_MS) {
                recentAttacks.remove(death.playerId());
                sendMessage(attack.name());
            }
        }

        var iterator = recentAttacks.values().iterator();
        while (iterator.hasNext()) {
            RecentAttack attack = iterator.next();
            PlayerEntity player = attack.player();
            if (now - attack.time() <= KILL_TIMEOUT_MS
                    && (player.getRemovalReason() == Entity.RemovalReason.KILLED
                    || !player.isRemoved() && player.getHealth() <= 0.0F)) {
                iterator.remove();
                sendMessage(attack.name());
            } else if (now - attack.time() > KILL_TIMEOUT_MS || player.isRemoved()) {
                iterator.remove();
            }
        }
    }

    private boolean acceptsTarget(PlayerEntity player) {
        return !player.isInvisible() && !player.isSpectator()
                && (player.getEquippedStack(EquipmentSlot.HEAD).isOf(Items.NETHERITE_HELMET)
                || player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.NETHERITE_CHESTPLATE)
                || player.getEquippedStack(EquipmentSlot.LEGS).isOf(Items.NETHERITE_LEGGINGS)
                || player.getEquippedStack(EquipmentSlot.FEET).isOf(Items.NETHERITE_BOOTS));
    }

    private void sendMessage(String targetName) {
        String value = getMessage();
        if (value.isBlank() || mc.player.networkHandler == null) return;
        mc.player.networkHandler.sendChatCommand("msg " + targetName + " " + value);
    }

    public void setMessage(String value) {
        message.setText(value == null ? "" : value.trim());
    }

    public String getMessage() {
        String value = message.getText();
        return value == null ? "" : value;
    }

    private record RecentAttack(PlayerEntity player, String name, long time) {
    }

    private record DeathNotification(UUID playerId, ClientWorld world, long time) {
    }
}
