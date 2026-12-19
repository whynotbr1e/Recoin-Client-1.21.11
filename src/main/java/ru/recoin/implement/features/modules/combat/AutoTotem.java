package ru.recoin.implement.features.modules.combat;

import com.adl.nativeprotect.Native;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.math.Box;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.packet.PacketEvent;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AutoTotem extends Module {
    SelectSetting modeSetting = new SelectSetting("Mode", "Swap logic")
            .value("Обычный", "DonutSMP").selected("Обычный");
    ValueSetting healthSetting = new ValueSetting("Max Health", "Maximum health for triggering Auto Totem")
            .setValue(4F).range(0.5F, 20F).step(0.5F);
    MultiSelectSetting swapTo = new MultiSelectSetting("Swap To", "Prefer selected talismans when Auto Totem triggers")
            .value("Mraka", "Tirana", "Demona", "Vihrya");
    MultiSelectSetting triggerSetting = new MultiSelectSetting("Triggers", "Select in which case the Totem will be taken")
            .value("Crystal", "Anchor", "TNT", "TNT Minecart", "Fall", "Elytra", "Mace", "Creeper")
            .selected("Crystal", "Anchor", "Mace");
    ValueSetting elytraHealthSetting = new ValueSetting("Elytra Health", "Health threshold while gliding on elytra")
            .setValue(10F).range(2F, 20F).visible(() -> triggerSetting.isSelected("Elytra"));
    ValueSetting TNTRangeSetting = new ValueSetting("TNT Distance", "Distance to TNT for triggering Auto Totem")
            .setValue(8F).range(0F, 50F).visible(() -> triggerSetting.isSelected("TNT"));
    ValueSetting fallHeightSetting = new ValueSetting("Fall Height", "Minimum fall height to trigger Auto Totem")
            .setValue(15F).range(3F, 50F).visible(() -> triggerSetting.isSelected("Fall"));
    ValueSetting maceDistanceSetting = new ValueSetting("Mace Radius", "Horizontal radius to a player threatening with a mace")
            .setValue(5F).range(1F, 16F).step(0.5F).visible(() -> triggerSetting.isSelected("Mace"));
    ValueSetting creeperDistanceSetting = new ValueSetting("Creeper Distance", "Distance to a creeper to trigger Auto Totem")
            .setValue(4F).range(1F, 10F).visible(() -> triggerSetting.isSelected("Creeper"));

    ValueSetting tntMinecartRange = new ValueSetting("TNT Minecart Distance", "Distance to a TNT minecart for triggering Auto Totem")
            .setValue(6F).range(1F, 16F).step(0.5F).visible(() -> triggerSetting.isSelected("TNT Minecart"));

    BooleanSetting dontSwapWhileEating = new BooleanSetting("Don't Swap While Eating", "Don't swap the totem while eating or drinking, swap instantly once finished")
            .setValue(false);

    Map<Integer, Double> fallPeakHeights = new HashMap<>();
    Map<Integer, Integer> maceGroundTicks = new HashMap<>();
    Set<Integer> maceThreatPlayers = new HashSet<>();
    private static final long MACE_HOLD_NANOS = 200_000_000L;
    Map<Integer, Long> maceMissingSince = new HashMap<>();
    @NonFinal transient ClientWorld maceTrackingWorld;
    @NonFinal transient PlayerEntity maceTrackingPlayer;
    @NonFinal transient int maceTrackingAge = Integer.MIN_VALUE;
    @NonFinal transient ItemStack previousOffhand = ItemStack.EMPTY;
    @NonFinal transient net.minecraft.client.network.ClientPlayerEntity offhandPlayer;
    @NonFinal transient ClientWorld offhandWorld;
    @NonFinal transient boolean restorePending;

    @NonFinal
    float fallStartY;
    @NonFinal
    boolean wasFalling;
    @NonFinal
    boolean swapPending;
    @NonFinal
    transient int swapPendingUntil;
    @NonFinal
    transient int restorePendingUntil;
    @NonFinal
    transient boolean hotbarRefillPending;
    @NonFinal
    transient int hotbarRefillUntil;
    @NonFinal
    transient int hotbarRefillNext;
    @NonFinal
    transient ClientWorld refillWorld;
    @NonFinal
    transient boolean refillRequested;
    @NonFinal
    transient int refillDeadline;
    @NonFinal
    int threatCheckAge = Integer.MIN_VALUE;
    @NonFinal
    boolean immediateThreat;
    @NonFinal
    ClientWorld threatWorld;

    public static AutoTotem getInstance() {
        return ru.recoin.common.util.other.Instance.get(AutoTotem.class);
    }

    public boolean isHoldingTotem() {
        if (ru.recoin.implement.features.modules.player.AutoEC.isManagingInventory()) return false;
        return isState() && mc.player != null && mc.world != null && (swapPending || trigger());
    }

    public boolean blocksManualSwap() {
        return isHoldingTotem() && hasPlainTotem();
    }

    private boolean hasPlainTotem() {
        if (isPlainTotem(mc.player.getOffHandStack())) return true;
        return PlayerInventoryUtil.getSlot(s -> isPlayerInventorySlot(s) && isPlainTotem(s.getStack())) != null;
    }

    public static boolean isPlainTotem(ItemStack stack) {
        return isTotem(stack) && preservationRank(stack) == 0;
    }

    public AutoTotem() {
        super("AutoTotem", "Auto Totem", ModuleCategory.COMBAT);
        setup(modeSetting, swapTo, healthSetting, elytraHealthSetting, triggerSetting, TNTRangeSetting, fallHeightSetting,
                maceDistanceSetting, creeperDistanceSetting, tntMinecartRange, dontSwapWhileEating);
    }
    @Override
    public void deactivate() {
        previousOffhand = ItemStack.EMPTY;
        offhandPlayer = null;
        offhandWorld = null;
        restorePending = false;
        resetMaceTracking();
        swapPending = false;
        hotbarRefillPending = false;
        hotbarRefillNext = 0;
        refillWorld = null;
        refillRequested = false;
        refillDeadline = 0;
        threatCheckAge = Integer.MIN_VALUE;
        threatWorld = null;
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (ru.recoin.implement.features.modules.player.AutoEC.isManagingInventory()) return;
        if (mc.player == null || mc.world == null) return;
        if (offhandPlayer != mc.player || offhandWorld != mc.world) {
            previousOffhand = ItemStack.EMPTY;
            offhandPlayer = mc.player;
            offhandWorld = mc.world;
            restorePending = swapPending = hotbarRefillPending = false;
            hotbarRefillNext = 0;
            resetMaceTracking();
        }
        int age = mc.player.age;
        if (swapPending && age >= swapPendingUntil) swapPending = false;
        if (restorePending && age >= restorePendingUntil) restorePending = false;
        if (hotbarRefillPending && age >= hotbarRefillUntil) hotbarRefillPending = false;

        updateFallTracking();
        updatePlayerTracking();
        handleTotem();
        if (modeSetting.isSelected("DonutSMP") && !swapPending) refillHotbarTotem();
    }

    public boolean isSwapActivity() {
        if (ru.recoin.implement.features.modules.player.AutoEC.isManagingInventory()) return false;
        if (!isState() || mc.player == null || mc.world == null) return false;
        if (swapPending || restorePending) return true;
        ItemStack offHand = mc.player.getOffHandStack();
        if (!trigger()) return false;
        Slot best = findReadyTotem();
        return best != null && shouldReplaceOffhand(offHand, best.getStack());
    }

    public void onInventoryStored() {
        previousOffhand = ItemStack.EMPTY;
    }

    private int findHotbarTotem() {
        var inventory = mc.player.getInventory();
        int selected = inventory.getSelectedSlot();
        int fallback = -1;
        for (int offset = 0; offset < 10; offset++) {
            int slot = offset == 0 ? selected : offset == 1 ? 8 : offset - 2;
            ItemStack stack = inventory.getStack(slot);
            if (!isTotem(stack) || isCooldown(stack)) continue;
            if (fallback < 0 || swapRank(stack) < swapRank(inventory.getStack(fallback))) fallback = slot;
        }
        return fallback;
    }

    private boolean swapHandsForTotem() {
        if (mc.getNetworkHandler() == null || mc.interactionManager == null
                || !mc.player.playerScreenHandler.getCursorStack().isEmpty()) return false;
        int slot = findHotbarTotem();
        if (slot < 0) return false;
        var inventory = mc.player.getInventory();
        Slot best = findReadyTotem();
        if (best != null && swapRank(best.getStack()) < swapRank(inventory.getStack(slot))) return false;
        int selected = inventory.getSelectedSlot();
        ItemStack totem = inventory.getStack(slot);
        ItemStack offHand = mc.player.getOffHandStack();
        rememberOffhand(offHand);
        if (mc.player.isUsingItem()) mc.player.stopUsingItem();
        if (slot != selected) {
            inventory.setSelectedSlot(slot);
            mc.interactionManager.syncSelectedSlot();
        }
        mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                BlockPos.ORIGIN, Direction.DOWN));
        inventory.setStack(slot, offHand);
        mc.player.setStackInHand(Hand.OFF_HAND, totem);
        if (slot != selected) {
            inventory.setSelectedSlot(selected);
            mc.interactionManager.syncSelectedSlot();
        }
        return true;
    }

    private int findRefillSource() {
        int source = -1;
        for (int i = 9; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!isTotem(stack) || isCooldown(stack)) continue;
            if (source == -1 || swapRank(stack) < swapRank(mc.player.getInventory().getStack(source))) source = i;
        }
        return source;
    }

    private boolean canRefillHotbar() {
        return !isTotem(mc.player.getInventory().getStack(8))
                && (mc.player.getInventory().getSelectedSlot() != 8 || mc.player.getInventory().getStack(8).isEmpty())
                && !mc.player.isUsingItem() && mc.currentScreen == null
                && mc.player.currentScreenHandler == mc.player.playerScreenHandler
                && mc.player.playerScreenHandler.getCursorStack().isEmpty() && mc.interactionManager != null;
    }

    private boolean needsOffhandSwap() {
        ItemStack offHand = mc.player.getOffHandStack();
        Slot best = findReadyTotem();
        return trigger() && best != null && shouldReplaceOffhand(offHand, best.getStack());
    }

    private int swapRank(ItemStack stack) {
        return TalismanSelection.matches(stack, swapTo) ? -1 : preservationRank(stack);
    }

    private static int preservationRank(ItemStack stack) {
        return TotemPreservationPriority.rank(stack.getName().getString(), isEnchantedTotem(stack));
    }

    private Slot findReadyTotem() {
        // PlayerInventoryUtil chooses the maximum comparator value.
        return PlayerInventoryUtil.getSlot(
                s -> isPlayerInventorySlot(s) && isTotem(s.getStack()) && !isCooldown(s.getStack()),
                Comparator.comparingInt((Slot s) -> swapRank(s.getStack())).reversed());
    }

    private boolean shouldReplaceOffhand(ItemStack offhand, ItemStack candidate) {
        return !isTotem(offhand) || isCooldown(offhand)
                || swapRank(candidate) < swapRank(offhand);
    }

    private void refillHotbarTotem() {
        if (hotbarRefillPending || mc.player.age < hotbarRefillNext || !canRefillHotbar() || needsOffhandSwap()
                || findRefillSource() == -1) return;
        var player = mc.player;
        hotbarRefillPending = true;
        hotbarRefillUntil = player.age + 40;
        hotbarRefillNext = player.age + 40;
        ScreenWalkInventorySync.deltaRun(() -> {
            try {
                if (!isState() || mc.player != player || !canRefillHotbar()) return;
                int source = findRefillSource();
                if (source != -1) PlayerInventoryUtil.swap(player.playerScreenHandler.getSlot(source), 8, true);
            } finally {
                hotbarRefillPending = false;
            }
        });
    }

    @Native
    private void handleTotem() {
        if (trigger()) {
            if (dontSwapWhileEating.isValue() && isEating()) return;

            ItemStack offHandStack = mc.player.getOffHandStack();
            Slot slot = findReadyTotem();
            if (slot == null) return;
            boolean needSwap = shouldReplaceOffhand(offHandStack, slot.getStack());
            if (modeSetting.isSelected("DonutSMP") && !swapPending
                    && needSwap && swapHandsForTotem()) {
                return;
            }
            if (needSwap && !swapPending) {
                rememberOffhand(offHandStack);
                swapPending = true;
                swapPendingUntil = mc.player.age + 20;
                ScreenWalkInventorySync.deltaSwapHand(slot, Hand.OFF_HAND, true, () -> swapPending = false);
            }
        } else {
            restorePreviousOffhand();
        }
    }

    private void rememberOffhand(ItemStack stack) {
        if (previousOffhand.isEmpty() && !stack.isEmpty()) previousOffhand = stack.copy();
    }

    private void restorePreviousOffhand() {
        if (previousOffhand.isEmpty() || swapPending || restorePending) return;
        ItemStack offhand = mc.player.getOffHandStack();
        if (ItemStack.areItemsAndComponentsEqual(offhand, previousOffhand)
                || !offhand.isEmpty() && !isTotem(offhand)) {
            previousOffhand = ItemStack.EMPTY;
            return;
        }
        var player = mc.player;
        var world = mc.world;
        restorePending = true;
        restorePendingUntil = player.age + 40;
        ScreenWalkInventorySync.deltaRun(() -> {
            try {
                if (!isState() || mc.player != player || mc.world != world || trigger()) return;
                ItemStack current = player.getOffHandStack();
                if (ItemStack.areItemsAndComponentsEqual(current, previousOffhand)
                        || !current.isEmpty() && !isTotem(current)) {
                    previousOffhand = ItemStack.EMPTY;
                    return;
                }
                Slot original = PlayerInventoryUtil.getSlot(s -> isPlayerInventorySlot(s)
                        && ItemStack.areItemsAndComponentsEqual(s.getStack(), previousOffhand));
                if (original == null || !player.currentScreenHandler.getCursorStack().isEmpty()) return;
                PlayerInventoryUtil.swap(original, 40, true);
                if (ItemStack.areItemsAndComponentsEqual(player.getOffHandStack(), previousOffhand)) {
                    previousOffhand = ItemStack.EMPTY;
                }
            } finally {
                restorePending = false;
            }
        });
    }

    public static boolean isCooldown(ItemStack stack) {
        if (stack == null || stack.isEmpty() || mc.player == null) return false;
        var manager = mc.player.getItemCooldownManager();
        return manager.isCoolingDown(stack) || manager.isCoolingDown(Items.TOTEM_OF_UNDYING.getDefaultStack());
    }

    private static boolean isPlayerInventorySlot(Slot slot) {
        return slot != null && mc.player != null
                && slot.inventory == mc.player.getInventory()
                && slot.getIndex() >= 0
                && slot.getIndex() < 36;
    }

    private boolean hasReadyTotem() {
        if (mc.player == null) return false;
        return PlayerInventoryUtil.getSlot(
                s -> isPlayerInventorySlot(s) && isTotem(s.getStack()) && !isCooldown(s.getStack())
        ) != null;
    }

    public static boolean isTotem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.isOf(Items.TOTEM_OF_UNDYING)) return true;
        String name = stack.getName().getString().toLowerCase();
        return name.contains("тотем") || name.contains("totem");
    }

    public static boolean isEnchantedTotem(ItemStack stack) {
        if (!isTotem(stack)) return false;
        if (stack.hasEnchantments() || Boolean.TRUE.equals(stack.get(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE))) return true;
        var stored = stack.get(DataComponentTypes.STORED_ENCHANTMENTS);
        if (stored != null && !stored.isEmpty()) return true;
        var customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) return false;
        var nbt = customData.copyNbt();
        return nbt.getList("Enchantments").filter(list -> !list.isEmpty()).isPresent()
                || nbt.getList("ench").filter(list -> !list.isEmpty()).isPresent();
    }

    @Native
    public boolean trigger() {
        if (mc.player == null || mc.world == null) return false;
        updateTotemPopTracking();
        float elytra = mc.player.getEquippedStack(EquipmentSlot.CHEST).getItem().equals(Items.ELYTRA) ? 4 : 0;
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        ItemStack offHand = mc.player.getOffHandStack();
        boolean offHandReadyTotem = isTotem(offHand) && !isCooldown(offHand);
        if (!offHandReadyTotem && !hasReadyTotem()) {
            refillRequested = false;
            return false;
        }
        if (refillRequested) return true;
        if (health < healthSetting.getValue() + elytra) return true;
        if (isImmediateThreat()) return true;
        if (triggerSetting.isSelected("Fall")) {
            float fallDistance = fallStartY - (float) mc.player.getY();
            if (fallDistance >= fallHeightSetting.getValue() && mc.player.getVelocity().y < -0.1) return true;
        }
        if (triggerSetting.isSelected("Elytra") && mc.player.isGliding() && health <= elytraHealthSetting.getValue())
            return true;
        if (triggerSetting.isSelected("Mace") && isMaceThreat()) return true;
        if (triggerSetting.isSelected("Creeper") && isCreeperThreat()) return true;
        if (triggerSetting.isSelected("TNT Minecart") && isTntMinecartThreat()) return true;
        if (!triggerSetting.isSelected("TNT")) return false;
        double range = TNTRangeSetting.getValue();
        double rangeSquared = range * range;
        Box area = mc.player.getBoundingBox().expand(range);
        return !mc.world.getEntitiesByClass(TntEntity.class, area,
                entity -> mc.player.squaredDistanceTo(entity) < rangeSquared).isEmpty();
    }

    private boolean isTntMinecartThreat() {
        double range = tntMinecartRange.getValue();
        double rangeSquared = range * range;
        return !mc.world.getEntitiesByClass(TntMinecartEntity.class, mc.player.getBoundingBox().expand(range),
                entity -> entity.isAlive() && mc.player.squaredDistanceTo(entity) < rangeSquared).isEmpty();
    }

    private boolean isImmediateThreat() {
        if (threatWorld == mc.world && threatCheckAge == mc.player.age) return immediateThreat;
        threatWorld = mc.world;
        threatCheckAge = mc.player.age;
        immediateThreat = checkImmediateThreat();
        return immediateThreat;
    }

    private boolean checkImmediateThreat() {
        if (triggerSetting.isSelected("Crystal") && !mc.world.getEntitiesByClass(EndCrystalEntity.class,
                mc.player.getBoundingBox().expand(6.0D),
                entity -> mc.player.squaredDistanceTo(entity) <= 36.0D).isEmpty()) return true;
        if (!triggerSetting.isSelected("Anchor")) return false;
        BlockPos center = mc.player.getBlockPos();
        for (BlockPos pos : BlockPos.iterate(center.add(-6, -6, -6), center.add(6, 6, 6))) {
            if (mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)) return true;
        }
        return false;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isReceive() || !(event.getPacket() instanceof EntityStatusS2CPacket status)
                || status.getStatus() != 35 || mc.player == null || mc.world == null) return;
        ClientWorld packetWorld = mc.world;
        PlayerEntity packetPlayer = mc.player;
        mc.execute(() -> {
            if (!isState() || mc.world != packetWorld || mc.player != packetPlayer
                    || status.getEntity(packetWorld) != packetPlayer) return;
            refillWorld = packetWorld;
            refillDeadline = packetPlayer.age + 20;
            refillRequested = true;
        });
    }

    private void updateTotemPopTracking() {
        if (!refillRequested) return;
        ItemStack offhand = mc.player.getOffHandStack();
        if (refillWorld != mc.world || mc.player.age >= refillDeadline
                || isTotem(offhand) && !isCooldown(offhand)) {
            refillRequested = false;
            refillWorld = null;
        }
    }

    private boolean isMaceThreat() {
        updatePlayerTracking();
        return !maceThreatPlayers.isEmpty();
    }

    private boolean hasLanded(PlayerEntity player) {
        if (!player.isOnGround() || Math.abs(player.getY() - player.lastY) > 0.001D) return false;
        Box body = player.getBoundingBox();
        Box feet = new Box(body.minX, body.minY - 0.05D, body.minZ, body.maxX, body.minY, body.maxZ);
        return !mc.world.isSpaceEmpty(player, feet);
    }

    private boolean isCreeperThreat() {
        double distance = creeperDistanceSetting.getValue();
        double distanceSquared = distance * distance;
        return !mc.world.getEntitiesByClass(CreeperEntity.class, mc.player.getBoundingBox().expand(distance),
                creeper -> mc.player.squaredDistanceTo(creeper) <= distanceSquared
                        && (creeper.getLerpedFuseTime(1.0F) > 0.0F || creeper.isIgnited())).isEmpty();
    }

    private void updateFallTracking() {
        boolean isFalling = mc.player.getVelocity().y < -0.1
                && !mc.player.isOnGround()
                && !mc.player.isClimbing()
                && !mc.player.isTouchingWater()
                && !mc.player.isGliding();

        if (isFalling && !wasFalling) {
            fallStartY = (float) mc.player.getY();
        }

        if (mc.player.isOnGround() || mc.player.isTouchingWater() || mc.player.isClimbing()) {
            fallStartY = (float) mc.player.getY();
        }

        wasFalling = isFalling;
    }

    private void updatePlayerTracking() {
        if (!triggerSetting.isSelected("Mace")) {
            resetMaceTracking();
            return;
        }
        if (maceTrackingWorld != mc.world || maceTrackingPlayer != mc.player) resetMaceTracking();
        if (maceTrackingAge == mc.player.age) return;
        maceTrackingWorld = mc.world;
        maceTrackingPlayer = mc.player;
        maceTrackingAge = mc.player.age;
        double radius = maceDistanceSetting.getValue();
        double releaseRadius = radius + 0.5D;
        long now = System.nanoTime();
        Map<Integer, Double> nextFallPeakHeights = new HashMap<>();
        Map<Integer, Integer> nextGroundTicks = new HashMap<>();
        Set<Integer> nextThreatPlayers = new HashSet<>();
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || !player.isAlive() || player.isSpectator() || FriendUtils.isFriend(player)) continue;
            int id = player.getId();
            double height = player.getY() - mc.player.getY();
            double distanceSquared = mc.player.squaredDistanceTo(player.getX(), mc.player.getY(), player.getZ());
            boolean hasMace = player.getMainHandStack().isOf(Items.MACE) || player.getOffHandStack().isOf(Items.MACE);
            double fallDistance = 0.0D;
            if (!player.isOnGround()) {
                double peak = Math.max(fallPeakHeights.getOrDefault(id, player.getY()), player.getY());
                nextFallPeakHeights.put(id, peak);
                fallDistance = peak - player.getY();
            }
            boolean threat = maceThreatPlayers.contains(id);
            if (hasMace && !player.isOnGround() && distanceSquared <= radius * radius && height <= 40.0D
                    && (height > 1.5D || fallDistance >= 1.5D && height >= -1.0D)) {
                threat = true;
            }
            int groundedTicks = hasLanded(player) ? maceGroundTicks.getOrDefault(id, 0) + 1 : 0;
            nextGroundTicks.put(id, groundedTicks);
            if (hasMace) {
                maceMissingSince.remove(id);
            } else if (threat) {
                long missingSince = maceMissingSince.computeIfAbsent(id, ignored -> now);
                threat = now - missingSince < MACE_HOLD_NANOS;
            }
            if (groundedTicks >= 3 || distanceSquared > releaseRadius * releaseRadius) {
                threat = false;
            }
            if (threat) nextThreatPlayers.add(id);
        }
        fallPeakHeights.clear();
        fallPeakHeights.putAll(nextFallPeakHeights);
        maceGroundTicks.clear();
        maceGroundTicks.putAll(nextGroundTicks);
        maceThreatPlayers.clear();
        maceThreatPlayers.addAll(nextThreatPlayers);
        maceMissingSince.keySet().retainAll(nextThreatPlayers);
    }

    private void resetMaceTracking() {
        maceMissingSince.clear();
        fallPeakHeights.clear();
        maceGroundTicks.clear();
        maceThreatPlayers.clear();
        maceTrackingWorld = null;
        maceTrackingPlayer = null;
        maceTrackingAge = Integer.MIN_VALUE;
    }

    private boolean isEating() {
        if (mc.player == null || !mc.player.isUsingItem()) return false;
        UseAction action = mc.player.getActiveItem().getUseAction();
        return action == UseAction.EAT || action == UseAction.DRINK;
    }
}
