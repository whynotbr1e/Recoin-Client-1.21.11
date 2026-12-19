package ru.recoin.implement.features.modules.render;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.item.PotionTrackerUtil;
import ru.recoin.common.util.item.UseTrackerText;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.packet.PacketEvent;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.List;
import java.util.Map;


public class PotionTracker extends Module {
    private static final long HELD_POTION_TTL_MS = 5_000L;

    private final SelectSetting mode = new SelectSetting("Режим", "Способ определения брошенного зелья")
            .value("Обычный", "FunTime").selected("Обычный");
    private final BooleanSetting showHitChance = new BooleanSetting("Показывать шанс попадания", "Показывать процент попадания")
            .setValue(true);

    private final transient it.unimi.dsi.fastutil.ints.IntOpenHashSet current = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
    private final Map<Integer, PotionData> trackedPotions = new HashMap<>();
    private final Map<Integer, HeldPotion> heldPotions = new HashMap<>();
    private final Map<Integer, ItemStack> lastHeldPotions = new HashMap<>();
    private final Map<Integer, Deque<HeldPotion>> pendingThrows = new HashMap<>();

    public PotionTracker() {
        super("PotionTracker", "UseTracker", ModuleCategory.RENDER);
        setup(mode, showHitChance);
    }

    @Override
    public void deactivate() {
        trackedPotions.clear();
        heldPotions.clear();
        lastHeldPotions.clear();
        pendingThrows.clear();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null) return;

        if (mode.isSelected("FunTime")) {
            trackedPotions.clear();
            heldPotions.clear();
            lastHeldPotions.clear();
            pendingThrows.clear();
            return;
        }

        long now = System.currentTimeMillis();
        heldPotions.values().removeIf(entry -> now - entry.seenAt > HELD_POTION_TTL_MS);
        pendingThrows.values().forEach(queue -> queue.removeIf(entry -> now - entry.seenAt > HELD_POTION_TTL_MS));
        pendingThrows.entrySet().removeIf(entry -> entry.getValue().isEmpty());

        current.clear();
        for (var entity : RenderEntityIndex.of(mc.world).projectiles) {
            if (!(entity instanceof PotionEntity potion) || mc.player.distanceTo(entity) > 100.0D) continue;

            current.add(entity.getId());
            PotionData data = trackedPotions.get(entity.getId());
            if (data == null) {
                ItemStack original = resolveOriginalStack(potion, now);
                data = new PotionData(original, entity.getX(), entity.getY(), entity.getZ());
                data.entity = potion;
                data.world = mc.world;
                trackedPotions.put(entity.getId(), data);
            } else {
                data.lastX = entity.getX();
                data.lastY = entity.getY();
                data.lastZ = entity.getZ();
            }
        }

        for (var it = trackedPotions.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            if (current.contains(entry.getKey().intValue())) continue;
            PotionData data = entry.getValue();
            it.remove();
            if (data != null && isRealSplash(data)) processSplash(data);
        }
    }

    private boolean isRealSplash(PotionData data) {
        if (data.world != mc.world) return false;
        if (mc.player.squaredDistanceTo(data.lastX, data.lastY, data.lastZ) > 48.0D * 48.0D) return false;
        var reason = data.entity == null ? null : data.entity.getRemovalReason();
        return reason == null || reason == net.minecraft.entity.Entity.RemovalReason.KILLED
                || reason == net.minecraft.entity.Entity.RemovalReason.DISCARDED;
    }

    private final transient IntOpenHashSet presentPlayers = new IntOpenHashSet();

    private void cacheHeldFunTimePotions(long now) {
        for (int slot = 0; slot < mc.player.getInventory().size(); slot++) {
            PotionTrackerUtil.observeDonationColor(mc.player.getInventory().getStack(slot));
        }

        presentPlayers.clear();
        for (PlayerEntity player : mc.world.getPlayers()) {
            int playerId = player.getId();
            presentPlayers.add(playerId);
            ItemStack current = splashPotionInHands(player);
            PotionTrackerUtil.observeDonationColor(current);
            ItemStack previous = lastHeldPotions.getOrDefault(playerId, ItemStack.EMPTY);

            if (!previous.isEmpty() && wasThrownOrChanged(previous, current)) {
                pendingThrows.computeIfAbsent(playerId, ignored -> new ArrayDeque<>())
                        .addLast(new HeldPotion(previous.copyWithCount(1), now));
            }

            if (!current.isEmpty()) {
                ItemStack copy = ItemStack.areEqual(previous, current) ? previous : current.copy();
                heldPotions.put(playerId, new HeldPotion(copy, now));
                lastHeldPotions.put(playerId, copy);
            } else {
                heldPotions.remove(playerId);
                lastHeldPotions.put(playerId, ItemStack.EMPTY);
            }
        }
        lastHeldPotions.keySet().removeIf(id -> !presentPlayers.contains(id));
        heldPotions.keySet().removeIf(id -> !presentPlayers.contains(id));
    }

    private boolean wasThrownOrChanged(ItemStack previous, ItemStack current) {
        return current.isEmpty()
                || !ItemStack.areItemsAndComponentsEqual(previous, current)
                || current.getCount() < previous.getCount();
    }

    private ItemStack splashPotionInHands(PlayerEntity player) {
        ItemStack main = player.getMainHandStack();
        if (main.isOf(Items.SPLASH_POTION)) return main;
        ItemStack off = player.getOffHandStack();
        return off.isOf(Items.SPLASH_POTION) ? off : ItemStack.EMPTY;
    }

    private ItemStack resolveOriginalStack(PotionEntity potion, long now) {
        ItemStack serverStack = potion.getStack().copy();
        if (!mode.isSelected("FunTime")) return serverStack;

        Entity owner = potion.getOwner();
        if (owner != null) {
            HeldPotion cached = pollPending(owner.getId(), now);
            if (cached == null) cached = heldPotions.get(owner.getId());
            if (cached != null && now - cached.seenAt <= HELD_POTION_TTL_MS) return cached.stack.copy();
        }

        HeldPotion nearest = null;
        double nearestDistance = 12.25D;
        for (PlayerEntity player : mc.world.getPlayers()) {
            HeldPotion cached = peekPending(player.getId(), now);
            if (cached == null) cached = heldPotions.get(player.getId());
            if (cached == null || now - cached.seenAt > HELD_POTION_TTL_MS) continue;
            double distance = player.squaredDistanceTo(potion);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = cached;
            }
        }
        if (nearest == null) return serverStack;

        for (Map.Entry<Integer, Deque<HeldPotion>> entry : pendingThrows.entrySet()) {
            if (entry.getValue().peekFirst() == nearest) {
                entry.getValue().pollFirst();
                break;
            }
        }
        return nearest.stack.copy();
    }

    private HeldPotion pollPending(int playerId, long now) {
        Deque<HeldPotion> queue = pendingThrows.get(playerId);
        if (queue == null) return null;
        while (!queue.isEmpty() && now - queue.peekFirst().seenAt > HELD_POTION_TTL_MS) queue.pollFirst();
        return queue.pollFirst();
    }

    private HeldPotion peekPending(int playerId, long now) {
        Deque<HeldPotion> queue = pendingThrows.get(playerId);
        if (queue == null) return null;
        while (!queue.isEmpty() && now - queue.peekFirst().seenAt > HELD_POTION_TTL_MS) queue.pollFirst();
        return queue.peekFirst();
    }

    private void processSplash(PotionData data) {
        Box area = new Box(data.lastX - 4.0D, data.lastY - 2.0D, data.lastZ - 4.0D,
                data.lastX + 4.0D, data.lastY + 2.0D, data.lastZ + 4.0D);
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player.getBoundingBox().intersects(area)) handlePlayerHit(player, data);
        }
    }

    private void handlePlayerHit(LivingEntity player, PotionData data) {
        double dx = player.getX() - data.lastX;
        double dz = player.getZ() - data.lastZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > 4.0D) return;

        List<StatusEffectInstance> effects = mode.isSelected("FunTime")
                ? PotionTrackerUtil.getPotionEffects(data.stack)
                : getPotionEffects(data.stack);
        double hitChance = Math.max(0.0D, 1.0D - distance / 4.0D) * 100.0D;
        String donationName = mode.isSelected("FunTime")
                ? PotionTrackerUtil.resolveDonationPotionName(data.stack)
                : null;
        DonationPotion potionEnum = DonationPotion.byName(donationName);
        MutableText potionDisplay = potionEnum != null
                ? potionEnum.gradientText()
                : UseTrackerText.item(data.stack);
        reportPotion(player, potionDisplay, effects, hitChance / 100.0D);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend() || !(event.getPacket() instanceof WorldEventS2CPacket packet)
                || packet.getEventId() != 2002 || !mode.isSelected("FunTime")) return;

        DonationPotion potion = DonationPotion.byColor(packet.getData());
        if (potion != null) {
            BlockPos pos = packet.getPos();
            mc.execute(() -> {
                if (mc.world != null && isState() && mode.isSelected("FunTime")) {
                    processFunTimeSplash(pos, potion);
                }
            });
        }
    }

    private void processFunTimeSplash(BlockPos pos, DonationPotion potion) {
        Vec3d splash = pos.toCenterPos();
        Box area = new Box(pos.getX() - 4.0D, pos.getY() - 4.0D, pos.getZ() - 4.0D,
                pos.getX() + 5.0D, pos.getY() + 5.0D, pos.getZ() + 5.0D);
        for (PlayerEntity player : mc.world.getEntitiesByClass(PlayerEntity.class, area, LivingEntity::isAlive)) {
            Box box = player.getBoundingBox();
            double dx = splash.x - MathHelper.clamp(splash.x, box.minX, box.maxX);
            double dy = splash.y - MathHelper.clamp(splash.y, box.minY, box.maxY);
            double dz = splash.z - MathHelper.clamp(splash.z, box.minZ, box.maxZ);
            double factor = 1.0D - Math.sqrt(dx * dx + dy * dy + dz * dz) / 4.0D;
            if (factor > 0.0D) handleFunTimeHit(player, potion, factor);
        }
    }

    private void handleFunTimeHit(PlayerEntity player, DonationPotion potion, double factor) {
        reportPotion(player, potion.gradientText(), PotionTrackerUtil.donationEffects(potion.displayName), factor);
    }

    private void reportPotion(LivingEntity player, Text potion, List<StatusEffectInstance> effects, double factor) {
        MutableText message = UseTrackerText.prefix().append(UseTrackerText.player(player))
                .append(Text.literal(" получил ").formatted(Formatting.GRAY)).append(potion);
        if (showHitChance.isValue()) {
            message.append(Text.literal(" (" + MathHelper.floor(factor * 100.0D) + "%)").formatted(Formatting.GREEN));
        }
        printLine(message);
        for (StatusEffectInstance effect : effects) {
            int duration = Math.max(0, MathHelper.floor(effect.getDuration() * factor + 0.5D));
            if (duration <= 20 && !effect.getEffectType().value().isInstant()) continue;
            int seconds = duration / 20;
            Formatting color = effectColor(effect);
            MutableText line = Text.literal("  ")
                    .append(effect.getEffectType().value().getName().copy().formatted(color))
                    .append(Text.literal(" " + toRoman(effect.getAmplifier() + 1)).formatted(color));
            if (!effect.getEffectType().value().isInstant()) {
                line.append(Text.literal(" — " + seconds / 60 + ":" + String.format("%02d", seconds % 60))
                        .formatted(Formatting.GRAY));
            }
            printLine(line);
        }
    }

    private Formatting effectColor(StatusEffectInstance effect) {
        var type = effect.getEffectType();
        if (type.equals(StatusEffects.SPEED)) return Formatting.AQUA;
        if (type.equals(StatusEffects.STRENGTH) || type.equals(StatusEffects.HASTE)) return Formatting.YELLOW;
        if (type.equals(StatusEffects.REGENERATION) || type.equals(StatusEffects.INSTANT_HEALTH)) return Formatting.LIGHT_PURPLE;
        return type.value().getCategory() == StatusEffectCategory.HARMFUL ? Formatting.RED : Formatting.GRAY;
    }

    private void printLine(MutableText line) {
        mc.inGameHud.getChatHud().addMessage(line);
    }

    private List<StatusEffectInstance> getPotionEffects(ItemStack stack) {
        PotionContentsComponent component = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (component == null) return List.of();
        List<StatusEffectInstance> effects = new ArrayList<>();
        component.getEffects().forEach(effects::add);
        return effects;
    }

    private String toRoman(int number) {
        return switch (number) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V";
            case 6 -> "VI"; case 7 -> "VII"; case 8 -> "VIII"; case 9 -> "IX"; case 10 -> "X";
            default -> String.valueOf(number);
        };
    }

    private record HeldPotion(ItemStack stack, long seenAt) { }

    enum DonationPotion {
        POPPER("Хлопушка", new int[]{16738740}, new int[]{16711765, 16727869, 16743972, 16760076, 14410269, 9628759, 4846994, 65484}),
        HOLY_WATER("Святая вода", new int[]{16777215}, new int[]{16777163, 16777148, 16777132, 16777117, 16777102, 16777087, 16776815, 16776800, 16776785, 16776769, 16776754}),
        RAGE("Зелье Гнева", new int[]{10040115}, new int[]{9109504, 10620416, 12131328, 13707520, 15218432, 16729344, 16732928, 16736512, 16740352, 16743936, 16747520}),
        PALADIN("Зелье Палладина", new int[]{65535}, new int[]{13762395, 14090092, 14417789, 14745486, 15007648, 15335345, 15663042, 15990739, 15663042, 15335345, 15007648, 14745486, 14417789, 14090092, 13762395}),
        ASSASSIN("Зелье Ассасина", new int[]{3355443}, new int[]{4277061, 4603456, 4929850, 5256245, 5516848, 5843242, 6169637, 6496032, 6822427, 7148821, 7409424, 7735819, 8062213, 8388608}),
        RADIATION("Зелье Радиации", new int[]{3329330}, new int[]{16774970, 16250192, 15659878, 15135100, 14545043, 14020265, 13429951, 12905919, 12382378, 11858836, 11269759, 10746217, 10222676, 9699134}),
        SLEEPING("Снотворное", new int[]{255, 4737096}, new int[]{4132250, 3219615, 2306725, 1394090, 481455, 812728, 2322884, 3833041, 5408733, 6918889});

        final String displayName;
        private final int[] colors;
        private final int[] nameColors;

        DonationPotion(String displayName, int[] colors, int[] nameColors) {
            this.displayName = displayName;
            this.colors = colors;
            this.nameColors = nameColors;
        }

        public MutableText gradientText() {
            String full = "[★] " + displayName;
            int start = full.indexOf(' ') + 1;
            MutableText text = Text.empty();
            for (int i = 0; i < full.length(); i++) {
                int color = i < start ? nameColors[0] : nameColors[Math.min(i - start, nameColors.length - 1)];
                text.append(Text.literal(String.valueOf(full.charAt(i)))
                        .styled(style -> style.withColor(color).withBold(true)));
            }
            return text;
        }

        private static DonationPotion byName(String name) {
            if (name == null) return null;
            for (DonationPotion p : values()) {
                if (p.displayName.equalsIgnoreCase(name)) return p;
            }
            return null;
        }

        static DonationPotion byColor(int color) {
            int rgb = color & 0xFFFFFF;
            for (DonationPotion potion : values()) {
                for (int accepted : potion.colors) {
                    if ((accepted & 0xFFFFFF) == rgb) return potion;
                }
            }
            return null;
        }
    }

    private static final class PotionData {
        private final ItemStack stack;
        private double lastX, lastY, lastZ;
        private PotionEntity entity;
        private net.minecraft.world.World world;
        private PotionData(ItemStack stack, double x, double y, double z) {
            this.stack = stack; this.lastX = x; this.lastY = y; this.lastZ = z;
        }
    }
}
