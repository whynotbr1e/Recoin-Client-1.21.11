package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.warden.FarmStats;
import ru.recoin.common.util.warden.MedkaLootPolicy;
import ru.recoin.common.util.warden.WardenSafeNavigator;
import ru.recoin.common.util.warden.navigation.WardenBaritone;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AutoMedka extends WardenFarmBase {
    private static final int CENTER_X = 2000;
    private static final int CENTER_Z = 2000;
    private static final int RADIUS = 100;
    private static final int MIN_Y = -64;
    private static final int MAX_Y = 120;
    private static final double REACH_SQUARED = 3.2D * 3.2D;
    private static final double PICKUP_RADIUS = 6.0D;
    private static final long DROP_WINDOW = 20_000L;
    private static final long POT_TIMEOUT = 90_000L;
    private static final long POT_RETRY = 30_000L;
    private static final long POT_STUCK = 6_000L;
    private static final double STAND_REACH_SQUARED = 3.0D * 3.0D;
    private static final long DROP_TIMEOUT = 6_000L;
    private static final int DEPOSIT_ITEMS = 4;
    private static final String[] BARITONE_PROFILE = {
            "#set allowBreak false",
            "#set allowPlace false",
            "#set allowSprint true",
            "#set sprintInWater true",
            "#set allowParkour true",
            "#set allowDiagonalDescend true",
            "#set allowDownward true",
            "#set avoidance true",
            "#set allowVines false",
            "#set costHeuristic 3.5",
            "#set primaryTimeoutMS 100",
            "#set failureTimeoutMS 700",
            "#set planAheadPrimaryTimeoutMS 1500",
            "#set planAheadFailureTimeoutMS 1500",
            "#set movementTimeoutTicks 40",
            "#set freeLook true",
            "#set smoothLook true",
            "#set smoothLookTicks 4",
            "#set randomLooking 0.35",
            "#set randomLooking113 0.35",
            "#set renderPath true",
            "#set renderPathAsLine true",
            "#set renderGoal false",
            "#set chunkCaching false",
            "#set pruneRegionsFromRAM true"
    };

    private final Set<BlockPos> pots = new HashSet<>();
    private final Set<Integer> ignoredDrops = new HashSet<>();
    private final Map<BlockPos, Long> potRetryAt = new HashMap<>();
    private final List<BrokenPot> brokenPots = new ArrayList<>();
    private BlockPos potTarget;
    private BlockPos potStand;
    private long potSince;
    private long nextPotScanAt;
    private long nextPotSelectionAt;
    private long nextPotPathAt;
    private long nextAttackAt;
    private int pickupEntityId = -1;
    private long dropSince;
    private long potProgressAt;
    private double potBestDistance = Double.MAX_VALUE;
    private boolean attackingPot;
    private ClientWorld potWorld;
    private long lastPotTick;

    public AutoMedka() {
        super("AutoMedka", "Auto Medka");
        movementMode.visible(() -> false);
    }

    @Override
    protected boolean forcesBaritone() {
        return true;
    }

    @Override
    protected void navigateTo(BlockPos pos, int radius, long now) {
        if (pos == null || mc.player == null || mc.world == null) return;
        WardenBaritone.profile(true, BARITONE_PROFILE);
        WardenBaritone.command("#go " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
    }

    @Override
    protected boolean isBaritonePathing() {
        return WardenBaritone.hasPath() || WardenBaritone.calculating();
    }

    @Override
    protected void cancelBaritonePathing() {
        super.cancelBaritonePathing();
        WardenBaritone.stop();
    }

    public static AutoMedka getInstance() {
        return Instance.get(AutoMedka.class);
    }

    @Override
    public void deactivate() {
        stopBreakingPot();
        super.deactivate();
        WardenBaritone.profile(false, BARITONE_PROFILE);
        pots.clear();
        potRetryAt.clear();
        brokenPots.clear();
        ignoredDrops.clear();
        potTarget = null;
        potStand = null;
        pickupEntityId = -1;
        potWorld = null;
        nextPotScanAt = nextPotSelectionAt = nextPotPathAt = nextAttackAt = lastPotTick = 0L;
    }

    @Override
    protected boolean wantsDeposit() {
        return countDepositItems() > DEPOSIT_ITEMS;
    }

    @Override
    protected boolean prefersExtraLoot(BlockPos chest, long remaining, long now) {
        if (mc.player == null || mc.world == null || !insideDungeon(mc.player.getEntityPos())) return false;
        refreshPots(now);
        if (finishesExtraLoot(now)) return true;
        if (potTarget == null && now < nextPotSelectionAt) return false;
        BlockPos candidate = potTarget != null && isPot(potTarget) ? potTarget : nearestPot();
        if (candidate == null) {
            nextPotSelectionAt = now + 750L;
            return false;
        }
        double potDistance = candidate == null ? Double.POSITIVE_INFINITY
                : mc.player.getEyePos().squaredDistanceTo(candidate.toCenterPos());
        double chestDistance = chest == null ? Double.POSITIVE_INFINITY
                : mc.player.getEyePos().squaredDistanceTo(chest.toCenterPos());
        Vec3d visibleChest = chest != null && chestDistance <= 25.0D ? visiblePoint(chest) : null;
        boolean chestReachable = visibleChest != null
                && mc.player.getEyePos().squaredDistanceTo(visibleChest) <= 20.25D;
        return MedkaLootPolicy.pursuePot(potDistance, chestDistance, chestReachable, remaining);
    }

    @Override
    protected boolean continuesLootDuringPvpCooldown() {
        return true;
    }

    @Override
    protected void pauseExtraLoot() {
        stopBreakingPot();
    }

    private boolean finishesExtraLoot(long now) {
        return attackingPot || waitingForDrops(now) || nearestDrop() != null;
    }

    private boolean waitingForDrops(long now) {
        return brokenPots.stream().anyMatch(pot -> now - pot.brokenAt() < 650L);
    }

    @Override
    protected boolean autoAssignsBase() {
        return false;
    }

    @Override
    protected TextSetting supplyMemory() {
        AutoWarden warden = AutoWarden.getInstance();
        return warden != null ? warden.supplyMemory() : super.supplyMemory();
    }

    @Override
    protected TextSetting lootMemory() {
        AutoWarden warden = AutoWarden.getInstance();
        return warden != null ? warden.lootMemory() : super.lootMemory();
    }

    @Override
    protected boolean isLootContainer(BlockState state) {
        return state.isOf(Blocks.BARREL) || super.isLootContainer(state);
    }

    @Override
    protected String commandLabel() {
        return "medka";
    }

    @Override
    protected int dungeonMinX() {
        return CENTER_X - RADIUS;
    }

    @Override
    protected int dungeonMaxX() {
        return CENTER_X + RADIUS;
    }

    @Override
    protected int dungeonMinY() {
        return MIN_Y;
    }

    @Override
    protected int dungeonMaxY() {
        return MAX_Y;
    }

    @Override
    protected int dungeonMinZ() {
        return CENTER_Z - RADIUS;
    }

    @Override
    protected int dungeonMaxZ() {
        return CENTER_Z + RADIUS;
    }

    @Override
    protected boolean handleExtraLoot(long now) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return false;
        if (!insideDungeon(mc.player.getEntityPos())) return false;
        refreshPots(now);
        if (now - lastPotTick > 500L) {
            potSince = potProgressAt = now;
            potBestDistance = Double.MAX_VALUE;
            nextPotPathAt = 0L;
        }
        lastPotTick = now;
        if (potTarget != null && mc.world.isChunkLoaded(potTarget) && !isPot(potTarget)) {
            if (attackingPot && mc.world.getBlockState(potTarget).isAir()) {
                brokenPots.add(new BrokenPot(potTarget, now));
                FarmStats.pot();
            }
            pots.remove(potTarget);
            stopBreakingPot();
            potTarget = potStand = null;
        }
        return collectPots(now);
    }

    private void refreshPots(long now) {
        if (potWorld != mc.world) {
            stopBreakingPot();
            potWorld = mc.world;
            pots.clear();
            potRetryAt.clear();
            brokenPots.clear();
            ignoredDrops.clear();
            potTarget = potStand = null;
            pickupEntityId = -1;
            nextPotScanAt = nextPotSelectionAt = nextPotPathAt = nextAttackAt = 0L;
        }
        if (now >= nextPotScanAt) {
            scanPots();
            nextPotScanAt = now + 1_000L;
        }
        brokenPots.removeIf(pot -> now - pot.brokenAt() > DROP_WINDOW);
        potRetryAt.values().removeIf(until -> until <= now);
    }

    private boolean collectPots(long now) {
        if (brokenPots.isEmpty()) ignoredDrops.clear();
        ItemEntity drop = nearestDrop();
        if (drop != null && drop.getId() == pickupEntityId && now - dropSince > DROP_TIMEOUT) {
            ignoredDrops.add(drop.getId());
            pickupEntityId = -1;
            drop = nearestDrop();
        }
        if (drop != null) {
            stopBreakingPot();
            if (drop.getId() != pickupEntityId) {
                pickupEntityId = drop.getId();
                dropSince = now;
                nextPotPathAt = 0L;
            }
            if (now >= nextPotPathAt) {
                navigateTo(drop.getBlockPos(), 0, now);
                nextPotPathAt = now + 700L;
            }
            return true;
        }
        pickupEntityId = -1;
        if (waitingForDrops(now)) {
            stopWalking();
            return true;
        }

        if (potTarget != null) {
            double distance = mc.player.getEyePos().distanceTo(potTarget.toCenterPos());
            if (distance < potBestDistance - 0.75D) {
                potBestDistance = distance;
                potProgressAt = now;
            }
            if (isBaritonePathing()) potProgressAt = now;
        }
        if (potTarget != null && (!isPot(potTarget) || now - potSince > POT_TIMEOUT || now - potProgressAt > POT_STUCK)) {
            stopBreakingPot();
            if (isPot(potTarget)) potRetryAt.put(potTarget, now + POT_RETRY);
            else pots.remove(potTarget);
            potTarget = null;
            cancelBaritonePathing();
        }
        if (potTarget == null) {
            if (now < nextPotSelectionAt) return false;
            potTarget = nearestPot();
            potSince = potProgressAt = now;
            potBestDistance = Double.MAX_VALUE;
            nextPotPathAt = 0L;
            if (potTarget == null) {
                nextPotSelectionAt = now + 750L;
                return false;
            }
        }

        Vec3d point = visiblePoint(potTarget);
        if (canBreakPot(potTarget, point)) {
            stopWalking();
            lookSilently(point);
            BlockHitResult hit = aimedHit(potTarget, 3.2D);
            if (hit != null) {
                selectPotTool();
                if (!attackingPot || !mc.interactionManager.isBreakingBlock() && now >= nextAttackAt) {
                    mc.interactionManager.attackBlock(potTarget, hit.getSide());
                    attackingPot = true;
                    nextAttackAt = now + 250L;
                } else if (mc.interactionManager.isBreakingBlock()) {
                    mc.interactionManager.updateBlockBreakingProgress(potTarget, hit.getSide());
                }
                mc.player.swingHand(Hand.MAIN_HAND);
                potProgressAt = now;
            }
            return true;
        }
        stopBreakingPot();
        if (potStand == null) {
            potRetryAt.put(potTarget, now + POT_RETRY);
            potTarget = null;
            return true;
        }
        if (now >= nextPotPathAt) {
            navigateTo(potStand, 0, now);
            nextPotPathAt = now + 1_000L;
        }
        return true;
    }

    private BlockPos standSpotFor(BlockPos pot) {
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        double eyeHeight = mc.player.getEyeHeight(mc.player.getPose());
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -2; dy <= 1; dy++) {
                    if (dx == 0 && dz == 0 && dy >= -1) continue;
                    BlockPos side = pot.add(dx, dy, dz);
                    Vec3d feet = WardenSafeNavigator.standingPosition(side);
                    if (feet == null) continue;
                    Vec3d eye = feet.add(0.0D, eyeHeight, 0.0D);
                    if (Math.hypot(side.getX() - pot.getX(), side.getZ() - pot.getZ()) > 2.0D) continue;
                    double ddx = side.getX() + 0.5D - mc.player.getX();
                    double ddy = side.getY() - mc.player.getY();
                    double ddz = side.getZ() + 0.5D - mc.player.getZ();
                    double score = ddx * ddx + ddz * ddz + ddy * ddy * 3.0D;
                    if (score >= bestScore) continue;
                    Vec3d point = visiblePoint(eye, pot);
                    if (point == null || eye.squaredDistanceTo(point) > STAND_REACH_SQUARED) continue;
                    if (score < bestScore) {
                        bestScore = score;
                        best = side.toImmutable();
                    }
                }
            }
        }
        return best;
    }

    private void scanPots() {
        pots.removeIf(pos -> !isPot(pos));
        for (int chunkX = dungeonMinX() >> 4; chunkX <= dungeonMaxX() >> 4; chunkX++) {
            for (int chunkZ = dungeonMinZ() >> 4; chunkZ <= dungeonMaxZ() >> 4; chunkZ++) {
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(chunkX, chunkZ, false);
                if (chunk == null) continue;
                for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                    BlockPos pos = entry.getKey();
                    if (pos.getY() < dungeonMinY() || pos.getY() > dungeonMaxY()) continue;
                    if (pos.getX() < dungeonMinX() || pos.getX() > dungeonMaxX()
                            || pos.getZ() < dungeonMinZ() || pos.getZ() > dungeonMaxZ()) continue;
                    if (chunk.getBlockState(pos).isOf(Blocks.DECORATED_POT)) pots.add(pos.toImmutable());
                }
            }
        }
        BlockPos origin = mc.player.getBlockPos();
        BlockPos.Mutable cursor = new BlockPos.Mutable();
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                if (dx * dx + dz * dz > 144) continue;
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                if (x < dungeonMinX() || x > dungeonMaxX() || z < dungeonMinZ() || z > dungeonMaxZ()) continue;
                cursor.set(x, origin.getY(), z);
                if (!mc.world.isChunkLoaded(cursor)) continue;
                for (int y = Math.max(dungeonMinY(), origin.getY() - 6);
                     y <= Math.min(dungeonMaxY(), origin.getY() + 6); y++) {
                    cursor.set(x, y, z);
                    if (mc.world.getBlockState(cursor).isOf(Blocks.DECORATED_POT)) pots.add(cursor.toImmutable());
                }
            }
        }
    }

    private boolean isPot(BlockPos pos) {
        return mc.world.isChunkLoaded(pos) && mc.world.getBlockState(pos).isOf(Blocks.DECORATED_POT);
    }

    private BlockPos nearestPot() {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : pots) {
            if (potRetryAt.containsKey(pos) || !isPot(pos)) continue;
            double dy = pos.getY() + 0.5D - mc.player.getY();
            double distance = mc.player.getEyePos().squaredDistanceTo(pos.toCenterPos()) + dy * dy * 2.0D;
            if (distance < bestDistance) {
                Vec3d point = visiblePoint(pos);
                BlockPos stand = canBreakPot(pos, point)
                        ? mc.player.getBlockPos() : standSpotFor(pos);
                if (stand != null) {
                    bestDistance = distance;
                    best = pos;
                    potStand = stand;
                }
            }
        }
        return best;
    }

    private boolean canBreakPot(BlockPos pos, Vec3d point) {
        return point != null && mc.player.getEyePos().squaredDistanceTo(point) <= REACH_SQUARED
                && Math.hypot(pos.getX() + 0.5D - mc.player.getX(), pos.getZ() + 0.5D - mc.player.getZ()) <= 2.5D;
    }

    private ItemEntity nearestDrop() {
        if (brokenPots.isEmpty()) return null;
        ItemEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof ItemEntity item) || !item.isAlive() || item.cannotPickup()
                    || ignoredDrops.contains(item.getId())) continue;
            boolean fromPot = false;
            for (BrokenPot pot : brokenPots) {
                if (item.getEntityPos().squaredDistanceTo(pot.pos().toCenterPos()) <= PICKUP_RADIUS * PICKUP_RADIUS) {
                    fromPot = true;
                    break;
                }
            }
            if (!fromPot) continue;
            double distance = mc.player.squaredDistanceTo(item);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = item;
            }
        }
        return best;
    }

    private void selectPotTool() {
        BlockState state = mc.world.getBlockState(potTarget);
        int selected = mc.player.getInventory().getSelectedSlot();
        float bestSpeed = mc.player.getMainHandStack().getMiningSpeedMultiplier(state);
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                selected = slot;
                bestSpeed = speed;
            }
        }
        mc.player.getInventory().setSelectedSlot(selected);
    }

    private void stopBreakingPot() {
        if (attackingPot && mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        attackingPot = false;
    }

    public boolean controlsPotBreaking() {
        return isState() && attackingPot && potWorld == mc.world && mc.currentScreen == null
                && mc.player != null && !mc.player.isUsingItem()
                && System.currentTimeMillis() - lastPotTick < 250L;
    }

    @Override
    public String getPatrolStatus() {
        return super.getPatrolStatus() + " Ваз: " + pots.size()
                + (potTarget == null ? ", цель не выбрана." : ", цель: " + potTarget.toShortString() + ".");
    }

    private record BrokenPot(BlockPos pos, long brokenAt) {
    }
}
