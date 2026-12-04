package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.DrawEvent;

import java.util.Comparator;
import java.util.List;


public final class CreeperFarm extends Module {
    private static final BlockPos REGION_MIN = new BlockPos(2220, 14, 2000);
    private static final BlockPos REGION_MAX = new BlockPos(2320, 15, 2100);
    private static final int UNLOAD_AT = 64;
    private static final long ACTION_DELAY_MS = 160L;
    private static final long COMMAND_TIMEOUT_MS = 3_000L;

    private final BooleanSetting unloadGunpowder = new BooleanSetting(
            "Unload Gunpowder", "Store gunpowder after collecting more than one stack"
    ).setValue(false);

    private Object baritone;
    private State state = State.FARMING;
    private BlockPos patrolTarget;
    private BlockPos chestTarget;
    private int patrolIndex;
    private long lastJumpTick;
    private long nextActionAt;
    private long unloadStartedAt;
    private int kills;
    private int collectedGunpowder;
    private int lastGunpowderCount;
    private long startedAt;

    public CreeperFarm() {
        super("CreeperFarm", "Creeper Farm", ModuleCategory.MISC);
        setup(unloadGunpowder);
    }

    @Override
    public void activate() {
        baritone = BaritoneCompat.getPrimaryBaritone();
        state = State.FARMING;
        patrolTarget = null;
        chestTarget = null;
        patrolIndex = 0;
        lastJumpTick = 0L;
        nextActionAt = 0L;
        unloadStartedAt = 0L;
        kills = 0;
        collectedGunpowder = 0;
        lastGunpowderCount = countGunpowder();
        startedAt = System.currentTimeMillis();
    }

    @Override
    public void deactivate() {
        BaritoneCompat.cancelPathing(baritone);
        if (mc.player != null && mc.currentScreen instanceof GenericContainerScreen) {
            mc.player.closeHandledScreen();
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend() || mc.world == null) return;

        if (event.getPacket() instanceof EntityStatusS2CPacket status
                && status.getStatus() == 3
                && status.getEntity(mc.world) instanceof CreeperEntity) {
            kills++;
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }

        updateCollectedGunpowder();
        if (!isInsideFarm(mc.player.getBlockPos())) {
            BaritoneCompat.cancelPathing(baritone);
            return;
        }

        autoJump();
        if (System.currentTimeMillis() < nextActionAt) return;

        if (state == State.UNLOAD_CLAN || state == State.UNLOAD_ENDER || state == State.UNLOAD_CHEST) {
            tickUnload();
            return;
        }

        if (unloadGunpowder.isValue() && countGunpowder() > UNLOAD_AT) {
            startUnload();
            return;
        }

        List<CreeperEntity> creepers = creepers();
        CreeperEntity nearest = creepers.isEmpty() ? null : creepers.getFirst();
        if (nearest != null) {
            patrolTarget = null;
            tickCreeper(nearest);
            return;
        }

        ItemEntity loot = nearestSafeLoot();
        if (loot != null) {
            BaritoneCompat.goNear(baritone, loot.getBlockPos(), 1);
            state = State.COLLECTING_LOOT;
            return;
        }

        tickPatrol();
    }

    private void tickCreeper(CreeperEntity creeper) {
        state = State.FARMING;
        double distance = mc.player.distanceTo(creeper);
        if (distance > 4.5D) {
            BaritoneCompat.goNear(baritone, creeper.getBlockPos(), 4);
            return;
        }

        BaritoneCompat.cancelPathing(baritone);
        if (mc.player.getAttackCooldownProgress(0.4F) >= 0.9F) {
            mc.interactionManager.attackEntity(mc.player, creeper);
            mc.player.swingHand(Hand.MAIN_HAND);
            nextActionAt = System.currentTimeMillis() + ACTION_DELAY_MS;
        }
    }

    private void tickPatrol() {
        state = State.PATROLLING;
        if (patrolTarget == null) {
            patrolTarget = patrolPoint(patrolIndex++);
        }

        BaritoneCompat.goNear(baritone, patrolTarget, 4);
        if (mc.player.getBlockPos().isWithinDistance(patrolTarget, 5.0D)) {
            patrolTarget = null;
        }
    }

    private void startUnload() {
        state = State.UNLOAD_CLAN;
        chestTarget = null;
        unloadStartedAt = System.currentTimeMillis();
        mc.player.networkHandler.sendChatCommand("clan storage");
        nextActionAt = System.currentTimeMillis() + 500L;
    }

    private void tickUnload() {
        if (countGunpowder() == 0) {
            finishUnload();
            return;
        }

        if (mc.currentScreen instanceof GenericContainerScreen) {
            transferGunpowder();
            return;
        }

        long elapsed = System.currentTimeMillis() - unloadStartedAt;
        if (state == State.UNLOAD_CLAN && elapsed >= COMMAND_TIMEOUT_MS) {
            state = State.UNLOAD_ENDER;
            unloadStartedAt = System.currentTimeMillis();
            mc.player.networkHandler.sendChatCommand("ec");
            nextActionAt = System.currentTimeMillis() + 500L;
            return;
        }

        if (state == State.UNLOAD_ENDER && elapsed >= COMMAND_TIMEOUT_MS) {
            state = State.UNLOAD_CHEST;
            chestTarget = null;
            nextActionAt = System.currentTimeMillis();
        }

        if (state != State.UNLOAD_CHEST) return;

        if (chestTarget == null || !hasFreeSlot(chestTarget)) {
            chestTarget = nearestAvailableChest();
        }
        if (chestTarget == null) {
            state = State.FARMING;
            return;
        }

        if (mc.player.getBlockPos().isWithinDistance(chestTarget, 4.5D)) {
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                    new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(chestTarget), net.minecraft.util.math.Direction.UP, chestTarget, false));
            nextActionAt = System.currentTimeMillis() + 500L;
        } else {
            BaritoneCompat.goNear(baritone, chestTarget, 3);
        }
    }

    private void transferGunpowder() {
        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot.inventory instanceof PlayerInventory && slot.getStack().isOf(Items.GUNPOWDER)) {
                mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, slot.id, 1, SlotActionType.QUICK_MOVE, mc.player);
                nextActionAt = System.currentTimeMillis() + ACTION_DELAY_MS;
                return;
            }
        }

        mc.player.closeHandledScreen();
        finishUnload();
    }

    private void finishUnload() {
        BaritoneCompat.cancelPathing(baritone);
        state = State.FARMING;
        chestTarget = null;
        unloadStartedAt = 0L;
        nextActionAt = System.currentTimeMillis() + 250L;
    }

    private void autoJump() {
        long worldTick = mc.world.getTime();
        if (!mc.player.isOnGround() || mc.player.horizontalCollision || mc.options.jumpKey.isPressed() || worldTick - lastJumpTick <= 2L) {
            return;
        }
        lastJumpTick = worldTick;
        mc.player.jump();
    }

    private List<CreeperEntity> creepers() {
        return mc.world.getEntitiesByClass(CreeperEntity.class,
                        new Box(Vec3d.of(REGION_MIN), Vec3d.of(REGION_MAX.add(1, 1, 1))),
                        creeper -> creeper.isAlive() && creeper.getHealth() > 0.0F)
                .stream()
                .sorted(Comparator.comparingDouble(mc.player::distanceTo))
                .toList();
    }

    private ItemEntity nearestSafeLoot() {
        return mc.world.getEntitiesByClass(ItemEntity.class,
                        new Box(Vec3d.of(REGION_MIN), Vec3d.of(REGION_MAX.add(1, 1, 1))),
                        item -> item.getStack().isOf(Items.GUNPOWDER) || item.getStack().isOf(Items.EXPERIENCE_BOTTLE))
                .stream()
                .filter(item -> creepers().stream().noneMatch(creeper -> creeper.squaredDistanceTo(item) <= 36.0D))
                .min(Comparator.comparingDouble((ItemEntity item) -> mc.player.squaredDistanceTo(item)))
                .orElse(null);
    }

    private BlockPos patrolPoint(int index) {
        int chunksX = (REGION_MAX.getX() >> 4) - (REGION_MIN.getX() >> 4) + 1;
        int chunksZ = (REGION_MAX.getZ() >> 4) - (REGION_MIN.getZ() >> 4) + 1;
        int total = chunksX * chunksZ;
        int point = Math.floorMod(index, total);
        int chunkX = (REGION_MIN.getX() >> 4) + point / chunksZ;
        int chunkZ = (REGION_MIN.getZ() >> 4) + point % chunksZ;
        return new BlockPos(
                MathHelperClamp(chunkX * 16 + 8, REGION_MIN.getX(), REGION_MAX.getX()), REGION_MIN.getY(),
                MathHelperClamp(chunkZ * 16 + 8, REGION_MIN.getZ(), REGION_MAX.getZ())
        );
    }

    private int MathHelperClamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }

    private BlockPos nearestAvailableChest() {
        BlockPos closest = null;
        double closestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterate(REGION_MIN, REGION_MAX)) {
            if (!hasFreeSlot(pos)) continue;
            double distance = mc.player.squaredDistanceTo(Vec3d.ofCenter(pos));
            if (distance < closestDistance) {
                closest = pos.toImmutable();
                closestDistance = distance;
            }
        }
        return closest;
    }

    private boolean hasFreeSlot(BlockPos pos) {
        if (!(mc.world.getBlockEntity(pos) instanceof ChestBlockEntity chest)) return false;
        for (int i = 0; i < chest.size(); i++) {
            if (chest.getStack(i).isEmpty()) return true;
        }
        return false;
    }

    private int countGunpowder() {
        if (mc.player == null) return 0;
        int total = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isOf(Items.GUNPOWDER)) total += stack.getCount();
        }
        return total;
    }

    private void updateCollectedGunpowder() {
        int current = countGunpowder();
        if (current > lastGunpowderCount) collectedGunpowder += current - lastGunpowderCount;
        lastGunpowderCount = current;
    }

    private boolean isInsideFarm(BlockPos pos) {
        return pos.getX() >= REGION_MIN.getX() && pos.getX() <= REGION_MAX.getX()
                && pos.getY() >= REGION_MIN.getY() && pos.getY() <= REGION_MAX.getY()
                && pos.getZ() >= REGION_MIN.getZ() && pos.getZ() <= REGION_MAX.getZ();
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (mc.player == null || mc.world == null) return;
        long seconds = Math.max(0L, (System.currentTimeMillis() - startedAt) / 1000L);
        String stats = "CreeperFarm | " + state.title + " | powder: " + collectedGunpowder
                + " | kills: " + kills + " | " + String.format("%02d:%02d", seconds / 60L, seconds % 60L);
        event.getDrawContext().drawTextWithShadow(mc.textRenderer, stats, 8, 8, 0xFFFFFFFF);
    }

    private enum State {
        FARMING("farming"),
        COLLECTING_LOOT("collecting loot"),
        PATROLLING("patrolling"),
        UNLOAD_CLAN("unloading: clan"),
        UNLOAD_ENDER("unloading: ender chest"),
        UNLOAD_CHEST("unloading: chest");

        private final String title;

        State(String title) {
            this.title = title;
        }
    }
}
