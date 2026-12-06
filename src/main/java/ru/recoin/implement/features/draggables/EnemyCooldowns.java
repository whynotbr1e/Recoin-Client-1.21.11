package ru.recoin.implement.features.draggables;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.CooldownUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.potion.Potions;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.packet.PacketEvent;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class EnemyCooldowns implements QuickImports {
    private static final int CONSUME_TOLERANCE_TICKS = 3;

    private final Map<UUID, Tracked> players = new HashMap<>();
    private final Map<Kind, Long> learnedMillis = new ConcurrentHashMap<>();
    private final Queue<Integer> pearlOwners = new ConcurrentLinkedQueue<>();
    private volatile boolean resetRequested;
    private long ticks;

    public void packet(PacketEvent event) {
        if (!event.isReceive()) return;
        switch (event.getPacket()) {
            case CooldownUpdateS2CPacket packet -> {
                Kind kind = Kind.learnableFrom(Registries.ITEM.get(packet.cooldownGroup()));
                if (kind != null && packet.cooldown() > 0) {
                    learnedMillis.put(kind, packet.cooldown() * 50L);
                }
            }
            case EntitySpawnS2CPacket packet -> {
                if (packet.getEntityType() == EntityType.ENDER_PEARL && packet.getEntityData() != 0) {
                    pearlOwners.add(packet.getEntityData());
                }
            }
            case GameJoinS2CPacket packet -> resetRequested = true;
            default -> {
            }
        }
    }

    public void tick() {
        if (resetRequested) {
            resetRequested = false;
            players.clear();
            pearlOwners.clear();
        }
        if (mc.world == null) return;

        ticks++;
        long now = System.currentTimeMillis();
        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            Tracked tracked = players.computeIfAbsent(player.getUuid(), id -> new Tracked());
            if (tracked.lastSeen != ticks - 1) tracked.resetUsage();
            tracked.lastSeen = ticks;
            float absorption = player.getAbsorptionAmount();
            boolean gainedAbsorption = absorption > tracked.absorption;
            tracked.absorption = absorption;
            Kind active = trackConsume(player, tracked, now, gainedAbsorption);
            trackHand(player, tracked, Hand.MAIN_HAND, now, gainedAbsorption, active);
            trackHand(player, tracked, Hand.OFF_HAND, now, gainedAbsorption, active);
        }

        Integer ownerId;
        while ((ownerId = pearlOwners.poll()) != null) {
            Entity owner = mc.world.getEntityById(ownerId);
            if (owner instanceof PlayerEntity player) {
                start(players.computeIfAbsent(player.getUuid(), id -> new Tracked()), Kind.PEARL, now);
            }
        }

        players.values().removeIf(tracked -> {
            tracked.expiries.values().removeIf(expiry -> expiry <= now);
            return tracked.lastSeen != ticks && tracked.expiries.isEmpty();
        });
    }

    public Map<Kind, Long> timers(UUID playerId) {
        Tracked tracked = players.get(playerId);
        return tracked == null ? Collections.emptyMap() : tracked.expiries;
    }

    private Kind trackConsume(PlayerEntity player, Tracked tracked, long now, boolean gainedAbsorption) {
        Kind previous = tracked.useKind;
        if (gainedAbsorption && previous != null && previous.isApple()) {
            start(tracked, previous, now);
            tracked.useTicks = 0;
        }
        if (!player.isUsingItem()) {
            if (previous != null && tracked.useTicks >= tracked.useNeed - CONSUME_TOLERANCE_TICKS) {
                start(tracked, previous, now);
            }
            tracked.useKind = null;
            tracked.useTicks = 0;
            return previous;
        }

        ItemStack active = player.getActiveItem();
        Kind kind = Kind.consumable(active);
        if (kind != tracked.useKind) {
            tracked.useKind = kind;
            tracked.useTicks = 0;
            tracked.useNeed = active.getMaxUseTime(player);
        }
        if (kind == null) return previous;
        tracked.useTicks++;
        if (tracked.useTicks >= tracked.useNeed + CONSUME_TOLERANCE_TICKS) {
            start(tracked, kind, now);
            tracked.useTicks = 0;
        }
        return previous == null ? kind : previous;
    }

    private void trackHand(PlayerEntity player, Tracked tracked, Hand hand, long now,
                           boolean gainedAbsorption, Kind active) {
        ItemStack stack = player.getStackInHand(hand);
        Kind apple = Kind.apple(stack);
        Kind kind = apple != null ? apple : Kind.instant(stack);
        int index = hand.ordinal();
        Kind previous = tracked.handKinds[index];
        if (previous != null && stack.getCount() == tracked.handCounts[index] - 1) {
            if (previous.isApple() && (kind == previous || stack.isEmpty())
                    && (previous == active || gainedAbsorption)) {
                start(tracked, previous, now);
            } else if (!previous.isApple() && kind == previous) {
                start(tracked, previous, now);
            }
        }
        tracked.handKinds[index] = kind;
        tracked.handCounts[index] = stack.getCount();
    }

    private void start(Tracked tracked, Kind kind, long now) {
        tracked.expiries.put(kind, now + learnedMillis.getOrDefault(kind, kind.defaultMillis));
    }

    public enum Kind {
        HEALING(Items.POTION, null, 20_000L),
        GOLDEN_APPLE(Items.GOLDEN_APPLE, null, 30_000L),
        ENCHANTED_APPLE(Items.ENCHANTED_GOLDEN_APPLE, null, 60_000L),
        CHORUS(Items.CHORUS_FRUIT, null, 20_000L),
        PEARL(Items.ENDER_PEARL, null, 15_000L),
        CLEAR_DUST(Items.SUGAR, "явн", 30_000L),
        TRAP(Items.NETHERITE_SCRAP, "трап", 60_000L),
        PLAST(Items.DRIED_KELP, "пласт", 60_000L),
        DISORIENTATION(Items.ENDER_EYE, "дезориент", 60_000L),
        FREEZE_SNOWBALL(Items.SNOWBALL, "заморозк", 30_000L),
        DIVINE_AURA(Items.PHANTOM_MEMBRANE, "аур", 60_000L);

        private final Item item;
        private final String nameHint;
        private final long defaultMillis;
        private ItemStack icon;

        Kind(Item item, String nameHint, long defaultMillis) {
            this.item = item;
            this.nameHint = nameHint;
            this.defaultMillis = defaultMillis;
        }

        public ItemStack icon() {
            if (icon == null) {
                icon = this == HEALING
                        ? PotionContentsComponent.createStack(Items.POTION, Potions.HEALING)
                        : item.getDefaultStack();
            }
            return icon;
        }

        private static Kind consumable(ItemStack stack) {
            if (stack.isOf(Items.POTION)) return isHealing(stack) ? HEALING : null;
            if (stack.isOf(Items.CHORUS_FRUIT)) return CHORUS;
            return apple(stack);
        }

        private boolean isApple() {
            return this == GOLDEN_APPLE || this == ENCHANTED_APPLE;
        }

        private static Kind apple(ItemStack stack) {
            if (stack.isOf(Items.GOLDEN_APPLE)) return GOLDEN_APPLE;
            if (stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)) return ENCHANTED_APPLE;
            return null;
        }

        private static Kind instant(ItemStack stack) {
            if (stack.isEmpty()) return null;
            for (Kind kind : values()) {
                if (kind.nameHint != null && stack.isOf(kind.item)
                        && stack.getName().getString().toLowerCase(Locale.ROOT).contains(kind.nameHint)) {
                    return kind;
                }
            }
            return null;
        }

        private static Kind learnableFrom(Item item) {
            for (Kind kind : values()) {
                if (kind != HEALING && kind.item == item) return kind;
            }
            return null;
        }

        private static boolean isHealing(ItemStack stack) {
            if (stack.getName().getString().toLowerCase(Locale.ROOT).contains("исцел")) return true;
            PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (contents == null) return false;
            int effects = 0;
            boolean healing = false;
            for (StatusEffectInstance effect : contents.getEffects()) {
                effects++;
                healing |= effect.getEffectType() == StatusEffects.INSTANT_HEALTH;
            }
            return healing && effects == 1;
        }
    }

    private static final class Tracked {
        final Map<Kind, Long> expiries = new EnumMap<>(Kind.class);
        final Kind[] handKinds = new Kind[2];
        final int[] handCounts = new int[2];
        Kind useKind;
        int useTicks;
        int useNeed;
        float absorption = Float.NaN;
        long lastSeen = -1L;

        void resetUsage() {
            useKind = null;
            useTicks = 0;
            absorption = Float.NaN;
            handKinds[0] = null;
            handKinds[1] = null;
        }
    }
}
