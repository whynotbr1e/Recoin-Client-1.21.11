package ru.recoin.common.util.mining;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import ru.recoin.common.navigation.NavMoveInput;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.control.NavInventory;
import ru.recoin.common.navigation.control.NavRotationController;
import ru.recoin.common.navigation.pathfinding.MovementType;
import ru.recoin.common.navigation.pathfinding.PathFinder;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.tasks.MineBlockTask;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiPredicate;

public final class MineDigTask extends MineBlockTask {
    private static final double BASE_PICKAXE_REACH = 3.0;
    private static final double ERIDA_SPHERE_BONUS = 1.0;
    private static final double REACH_SAFETY_MARGIN = 0.15;
    private static final double ORPHAN_BOTTOM_IMMEDIATE_DIST = 4.5;
    private static final double TURN_WEIGHT = 1.15;
    private static final int MAX_TARGET_TICKS = 90;
    private static final int MAX_NO_HIT_TICKS = 35;

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final BiPredicate<BlockPos, BlockState> wanted;
    private final Set<BlockPos> blacklist;
    private final Set<BlockPos> tempSkipped = new HashSet<>();

    private BlockPos target;
    private BlockPos aimPos;
    private Vec3d aimPoint;
    private BlockPos moveGoal;
    private boolean wantJump;
    private List<MiningRoutePlanner.Cell> route = List.of();
    private List<PathNode> path = List.of();
    private int routeIndex;
    private int planCooldown;
    private int recheckCooldown;
    private int emptyPlanStreak;
    private int targetTicks;
    private int noHitTicks;
    private Vec3d lastCheckPos = Vec3d.ZERO;
    private long lastProgressMillis;
    private LadderRoute climbRoute;
    private int climbTicks;
    private boolean finished;

    private record LadderRoute(BlockPos bottomEntry, BlockPos ladderBottom, BlockPos topExit, MineEntrance side) {}

    public MineDigTask(BlockPos target, double reach) {
        this(target, null, null, reach);
    }

    public MineDigTask(BlockPos initialTarget, BiPredicate<BlockPos, BlockState> wanted,
                       Set<BlockPos> blacklist, double reach) {
        super(initialTarget, reach);
        this.target = initialTarget.toImmutable();
        this.wanted = wanted;
        this.blacklist = blacklist;
        this.lastProgressMillis = System.currentTimeMillis();
    }

    public static boolean hasEridaSphere(PlayerEntity player) {
        if (player == null) return false;
        ItemStack offhand = player.getOffHandStack();
        if (offhand == null || offhand.isEmpty()) return false;
        String name = MiningServerRules.clean(offhand.getName().getString()).toLowerCase(Locale.ROOT);
        return name.contains("сфера") && name.contains("эрид");
    }

    public static double effectiveReach(PlayerEntity player) {
        if (player == null) return BASE_PICKAXE_REACH - REACH_SAFETY_MARGIN;
        double serverLimit = BASE_PICKAXE_REACH + (hasEridaSphere(player) ? ERIDA_SPHERE_BONUS : 0.0);
        double attr = player.getBlockInteractionRange();
        double maxAllowed = attr > 0.5 ? Math.min(serverLimit, attr) : serverLimit;
        return Math.max(2.5, maxAllowed - REACH_SAFETY_MARGIN);
    }

    public long getLastProgressMillis() {
        return lastProgressMillis;
    }

    @Override
    public void onStart() {
        finished = false;
        aimPos = null;
        aimPoint = null;
        moveGoal = null;
        wantJump = false;
        climbRoute = null;
        climbTicks = 0;
        route = List.of();
        path = List.of();
        tempSkipped.clear();
        routeIndex = 0;
        planCooldown = 0;
        recheckCooldown = 0;
        emptyPlanStreak = 0;
        targetTicks = 0;
        noHitTicks = 0;
        lastProgressMillis = System.currentTimeMillis();
        if (mc.player != null) {
            lastCheckPos = mc.player.getEntityPos();
        }
        var movement = NavigationManager.getInstance().getMovementController();
        if (movement.isActive()) movement.reset();
    }

    @Override
    public void onTick() {
        if (mc.world == null || mc.player == null) {
            finished = true;
            return;
        }
        var movement = NavigationManager.getInstance().getMovementController();
        if (movement.isActive()) movement.reset();

        if (mc.currentScreen != null) {
            if (mc.options != null) {
                mc.options.attackKey.setPressed(false);
                mc.options.sprintKey.setPressed(false);
            }
            moveGoal = null;
            wantJump = false;
            return;
        }

        if (climbRoute != null) {
            tickClimbUp();
            return;
        }

        // Keep LMB and Sprint continuously held during the entire mining session.
        if (mc.options != null) {
            mc.options.attackKey.setPressed(true);
            mc.options.sprintKey.setPressed(true);
        }

        Vec3d playerPos = mc.player.getEntityPos();
        if (playerPos.squaredDistanceTo(lastCheckPos) > 0.04) {
            lastCheckPos = playerPos;
            noHitTicks = 0;
        }

        double currentReach = effectiveReach(mc.player);

        if (!isTargetValid(target)) {
            lastProgressMillis = System.currentTimeMillis();
            if (!selectNextTarget()) {
                finished = true;
                return;
            }
        } else if (wanted != null && (++targetTicks >= MAX_TARGET_TICKS || noHitTicks >= MAX_NO_HIT_TICKS)) {
            skipStalledTarget(target, targetTicks >= MAX_TARGET_TICKS);
            if (!selectNextTarget()) {
                finished = true;
                return;
            }
        }

        // If standing on the floor and only high ceiling blocks remain out of reach, climb a ladder to the top!
        if (shouldClimbForCeiling(currentReach)) {
            if (startClimbUp()) {
                tickClimbUp();
                return;
            }
        }

        Vec3d eye = mc.player.getEyePos();
        BlockPos preferredTarget = resolveBulldozerAim(eye, target, currentReach);
        Vec3d preferredPoint = bestAimPoint(eye, preferredTarget, currentReach);

        BlockHitResult los = checkBreakableLos(eye, preferredPoint, currentReach);
        boolean targetDirectlyMinable = los != null && !wouldBreakSupport(los.getBlockPos());

        if (wanted != null && !targetDirectlyMinable && --recheckCooldown <= 0) {
            recheckCooldown = 5;
            BlockPos better = selectTarget(mc.world, mc.player, wanted, blacklist, tempSkipped);
            if (better != null && !better.equals(target) && shouldSwitchTarget(target, better)) {
                switchTarget(better);
                if (shouldClimbForCeiling(currentReach) && startClimbUp()) {
                    tickClimbUp();
                    return;
                }
                preferredTarget = resolveBulldozerAim(eye, target, currentReach);
                preferredPoint = bestAimPoint(eye, preferredTarget, currentReach);
                los = checkBreakableLos(eye, preferredPoint, currentReach);
                targetDirectlyMinable = los != null && !wouldBreakSupport(los.getBlockPos());
            }
        }

        if (targetDirectlyMinable) {
            emptyPlanStreak = 0;
            BlockPos hitBlock = los.getBlockPos();
            if (!hitBlock.equals(preferredTarget)) {
                BlockPos adjusted = resolveBulldozerAim(eye, hitBlock, currentReach);
                Vec3d adjPoint = bestAimPoint(eye, adjusted, currentReach);
                BlockHitResult adjLos = checkBreakableLos(eye, adjPoint, currentReach);
                if (adjLos != null && !wouldBreakSupport(adjLos.getBlockPos())) {
                    aimPos = adjusted;
                    aimPoint = adjPoint;
                } else {
                    aimPos = hitBlock;
                    aimPoint = bestAimPoint(eye, hitBlock, currentReach);
                }
            } else {
                aimPos = preferredTarget;
                aimPoint = preferredPoint;
            }

            updateAdvanceRouteWhileMining(preferredTarget, currentReach);
            tickAimAndContinuousBreak(currentReach);
            return;
        }

        // Target is out of reach or protected under feet: follow A* route to a safe vantage point.
        if (planCooldown-- <= 0 || routeIndex >= route.size()) {
            planCooldown = 8;
            plan(currentReach, false);
        }
        while (routeIndex < route.size() && reached(pos(route.get(routeIndex)))) {
            routeIndex++;
        }

        if (routeIndex >= route.size()) {
            BlockPos feet = mc.player.getBlockPos();
            if (!MineBounds.containsFeet(feet.getX(), feet.getY(), feet.getZ()) && feet.getY() <= MineBounds.MIN_Y + 2) {
                BlockPos entryStep = new BlockPos(
                        MathHelper.clamp(feet.getX(), MineBounds.MIN_X, MineBounds.MAX_X),
                        MineBounds.MIN_Y,
                        MathHelper.clamp(feet.getZ(), MineBounds.MIN_Z, MineBounds.MAX_Z)
                );
                moveGoal = entryStep;
                wantJump = false;
                BlockPos entryObs = findRouteObstruction(entryStep);
                if (entryObs != null) {
                    aimPos = resolveBulldozerAim(eye, entryObs, currentReach);
                    aimPoint = bestAimPoint(eye, aimPos, currentReach);
                } else {
                    aimPos = preferredTarget;
                    aimPoint = preferredPoint;
                }
                tickAimAndContinuousBreak(currentReach);
                return;
            }

            if (mc.player.isOnGround()) {
                emptyPlanStreak++;
                if (emptyPlanStreak >= 2 && mc.player.getBlockY() <= MineBounds.MIN_Y + 2
                        && target.getY() >= MineBounds.MAX_Y - 3 && startClimbUp()) {
                    tickClimbUp();
                    return;
                }
                if (wanted != null && emptyPlanStreak >= 3) {
                    skipStalledTarget(target, true);
                    if (!selectNextTarget()) {
                        finished = true;
                        return;
                    }
                    preferredTarget = resolveBulldozerAim(eye, target, currentReach);
                    preferredPoint = bestAimPoint(eye, preferredTarget, currentReach);
                }
            }
            aimPos = preferredTarget;
            aimPoint = preferredPoint;
            moveGoal = null;
            wantJump = false;
            tickAimAndContinuousBreak(currentReach);
            return;
        }

        emptyPlanStreak = 0;
        BlockPos next = pos(route.get(routeIndex));
        BlockPos obstruction = findRouteObstruction(next);
        if (obstruction != null && !wouldBreakSupport(obstruction)) {
            BlockPos adjusted = resolveBulldozerAim(eye, obstruction, currentReach);
            if (wouldBreakSupport(adjusted)) adjusted = obstruction;
            Vec3d obsPoint = bestAimPoint(eye, adjusted, currentReach);
            BlockHitResult hit = checkBreakableLos(eye, obsPoint, currentReach);
            if (hit != null && !wouldBreakSupport(hit.getBlockPos())) {
                aimPos = hit.getBlockPos();
                aimPoint = bestAimPoint(eye, aimPos, currentReach);
            } else {
                aimPos = adjusted;
                aimPoint = obsPoint;
            }
            moveGoal = next;
            wantJump = false;
        } else {
            BlockPos smoothGoal = pickSmoothWalkGoal();
            moveGoal = smoothGoal;
            wantJump = next.getY() > mc.player.getBlockY()
                    && passable(mc.player.getBlockPos().up(2))
                    && passable(next)
                    && passable(next.up());

            double distToTarget = eye.distanceTo(preferredPoint);
            if (distToTarget <= currentReach + 2.5 && !wouldBreakSupport(preferredTarget)) {
                aimPos = preferredTarget;
                aimPoint = preferredPoint;
            } else {
                BlockPos upcomingObs = findUpcomingObstruction();
                if (upcomingObs != null && !wouldBreakSupport(upcomingObs)) {
                    aimPos = resolveBulldozerAim(eye, upcomingObs, currentReach);
                    aimPoint = bestAimPoint(eye, aimPos, currentReach);
                } else {
                    aimPos = null;
                    aimPoint = new Vec3d(smoothGoal.getX() + 0.5, smoothGoal.getY() + 1.5, smoothGoal.getZ() + 0.5);
                }
            }
        }

        tickAimAndContinuousBreak(currentReach);
    }

    private boolean shouldClimbForCeiling(double currentReach) {
        if (mc.player == null || target == null) return false;
        int feetY = mc.player.getBlockY();
        if (feetY > MineBounds.MIN_Y + 2) return false;
        int maxReachY = feetY + (hasEridaSphere(mc.player) ? 5 : 4);
        if (target.getY() <= maxReachY) return false;
        Vec3d eye = mc.player.getEyePos();
        Vec3d aim = bestAimPoint(eye, target, currentReach);
        return eye.squaredDistanceTo(aim) > currentReach * currentReach;
    }

    private LadderRoute findNearestLadder() {
        if (mc.world == null || mc.player == null) return null;
        LadderRoute best = null;
        double bestDist = Double.MAX_VALUE;
        for (MineEntrance side : MineEntrance.values()) {
            for (int offset : new int[]{0, -1, 1}) {
                for (int step = 0; step <= 2; step++) {
                    int x = side.x + side.dx * step + side.dz * offset;
                    int z = side.z + side.dz * step - side.dx * offset;
                    BlockPos topLadder = new BlockPos(x, MineBounds.MAX_Y, z);
                    if (!mc.world.isChunkLoaded(topLadder)
                            || !PathFinder.isClimbable(mc.world, topLadder)
                            || !PathFinder.isClimbable(mc.world, topLadder.down(4))) {
                        continue;
                    }
                    double d = mc.player.squaredDistanceTo(x + 0.5, MineBounds.MIN_Y, z + 0.5);
                    if (d < bestDist) {
                        bestDist = d;
                        BlockPos bottomEntry = new BlockPos(x + side.dx, MineBounds.MIN_Y, z + side.dz);
                        BlockPos ladderBottom = new BlockPos(x, MineBounds.MIN_Y, z);
                        BlockPos topExit = new BlockPos(x - side.dx, side.y, z - side.dz);
                        best = new LadderRoute(bottomEntry, ladderBottom, topExit, side);
                    }
                }
            }
        }
        return best;
    }

    private boolean startClimbUp() {
        LadderRoute found = findNearestLadder();
        if (found == null) return false;
        climbRoute = found;
        climbTicks = 0;
        route = List.of();
        routeIndex = 0;
        planCooldown = 0;
        lastProgressMillis = System.currentTimeMillis();
        return true;
    }

    private void tickClimbUp() {
        if (mc.player == null || mc.world == null || climbRoute == null) return;
        lastProgressMillis = System.currentTimeMillis();
        if (mc.options != null) {
            mc.options.attackKey.setPressed(false);
            mc.options.sprintKey.setPressed(false);
        }

        if (++climbTicks > 180) {
            climbRoute = null;
            route = List.of();
            planCooldown = 0;
            return;
        }

        double y = mc.player.getY();
        BlockPos topExit = climbRoute.topExit();
        BlockPos ladderBottom = climbRoute.ladderBottom();

        // Arrived at the top rim! Step cleanly onto topExit and resume top-down mining.
        if (y >= MineBounds.SURFACE_Y - 0.15) {
            double exitDist = Math.hypot(topExit.getX() + 0.5 - mc.player.getX(), topExit.getZ() + 0.5 - mc.player.getZ());
            if (exitDist < 0.75 && mc.player.isOnGround()) {
                climbRoute = null;
                moveGoal = null;
                wantJump = false;
                route = List.of();
                planCooldown = 0;
                emptyPlanStreak = 0;
                return;
            }
            moveGoal = topExit;
            wantJump = y < topExit.getY() - 0.15 && mc.player.horizontalCollision;
            aimPoint = new Vec3d(topExit.getX() + 0.5, topExit.getY() + 1.5, topExit.getZ() + 0.5);
            NavRotationController rotation = NavigationManager.getInstance().getRotationController();
            rotation.lookAt(aimPoint);
            rotation.updateMining();
            return;
        }

        double distToLadder = Math.hypot(ladderBottom.getX() + 0.5 - mc.player.getX(), ladderBottom.getZ() + 0.5 - mc.player.getZ());
        boolean onLadder = mc.player.isClimbing()
                || PathFinder.isClimbable(mc.world, mc.player.getBlockPos())
                || distToLadder < 0.85;

        if (onLadder) {
            // Walk straight into the ladder wall toward topExit to climb at full ladder speed.
            moveGoal = topExit;
            wantJump = !mc.player.isClimbing();
            aimPoint = new Vec3d(topExit.getX() + 0.5, mc.player.getEyeY() + 0.8, topExit.getZ() + 0.5);
            NavRotationController rotation = NavigationManager.getInstance().getRotationController();
            rotation.lookAt(aimPoint);
            rotation.updateMining();
            return;
        }

        // Still on the floor: walk to bottomEntry / ladderBottom first.
        if (planCooldown-- <= 0 || routeIndex >= route.size()) {
            planCooldown = 8;
            planFloorWalk(ladderBottom);
        }
        while (routeIndex < route.size() && reached(pos(route.get(routeIndex)))) {
            routeIndex++;
        }
        BlockPos goalStep = routeIndex < route.size() ? pos(route.get(routeIndex)) : ladderBottom;
        moveGoal = goalStep;
        wantJump = goalStep.getY() > mc.player.getBlockY() && passable(mc.player.getBlockPos().up(2));
        aimPoint = new Vec3d(goalStep.getX() + 0.5, mc.player.getEyeY(), goalStep.getZ() + 0.5);
        NavRotationController rotation = NavigationManager.getInstance().getRotationController();
        rotation.lookAt(aimPoint);
        rotation.updateMining();
    }

    private void planFloorWalk(BlockPos goalPos) {
        BlockPos rawStart = mc.player.getBlockPos();
        BlockPos start = (!passable(rawStart) && PathFinder.isStandable(mc.world, rawStart)) ? rawStart.up() : rawStart;
        MiningRoutePlanner.Grid grid = new MiningRoutePlanner.Grid() {
            @Override
            public boolean contains(MiningRoutePlanner.Cell cell) {
                boolean inWorkArea = cell.x() >= MineBounds.MIN_X - 4 && cell.x() <= MineBounds.MAX_X + 4
                        && cell.z() >= MineBounds.MIN_Z - 4 && cell.z() <= MineBounds.MAX_Z + 4
                        && cell.y() >= MineBounds.MIN_Y - 1 && cell.y() <= MineBounds.MIN_Y + 2;
                return (inWorkArea || cell.equals(cell(start))) && mc.world.isChunkLoaded(pos(cell));
            }

            @Override
            public double breakCost(MiningRoutePlanner.Cell cell) {
                BlockPos block = pos(cell);
                if (!mc.world.isChunkLoaded(block)) return Double.POSITIVE_INFINITY;
                if (passable(block)) return 0;
                return Double.POSITIVE_INFINITY;
            }

            @Override
            public boolean supports(MiningRoutePlanner.Cell cell) {
                BlockPos block = pos(cell);
                return mc.world.isChunkLoaded(block)
                        && (PathFinder.isStandable(mc.world, block) || PathFinder.isClimbable(mc.world, block));
            }
        };
        route = MiningRoutePlanner.find(grid, cell(start), cell(goalPos),
                point -> point.x() == goalPos.getX() && point.z() == goalPos.getZ(), 4000);
        routeIndex = Math.min(1, route.size());
    }

    private void updateAdvanceRouteWhileMining(BlockPos preferredTarget, double currentReach) {
        BlockPos feet = mc.player.getBlockPos();
        boolean elevated = feet.getY() > MineBounds.MIN_Y + 1;
        boolean outsideBounds = !MineBounds.containsFeet(feet.getX(), feet.getY(), feet.getZ());
        double dx = preferredTarget.getX() + 0.5 - mc.player.getX();
        double dz = preferredTarget.getZ() + 0.5 - mc.player.getZ();
        double hDist = Math.hypot(dx, dz);

        if (elevated) {
            // While mining from the top, NEVER walk closer than 2 blocks to the breaking block if standing on breakable ceiling!
            if (wouldBreakSupport(preferredTarget) || (!outsideBounds && hDist <= 2.35)) {
                moveGoal = null;
                wantJump = false;
                return;
            }
        } else if (!outsideBounds && hDist <= 0.85) {
            moveGoal = null;
            wantJump = false;
            return;
        }

        if (planCooldown-- <= 0 || routeIndex >= route.size()) {
            planCooldown = 8;
            plan(currentReach, !elevated);
        }
        while (routeIndex < route.size() && reached(pos(route.get(routeIndex)))) {
            routeIndex++;
        }

        if (routeIndex < route.size()) {
            BlockPos next = pos(route.get(routeIndex));
            if (elevated && wouldBreakSupportFrom(preferredTarget, next.getX(), next.getY(), next.getZ())) {
                moveGoal = null;
                wantJump = false;
                return;
            }
            boolean blockedStepUp = next.getY() > mc.player.getBlockY()
                    && (!passable(next) || !passable(next.up()) || !passable(feet.up(2)));
            moveGoal = next;
            wantJump = next.getY() > mc.player.getBlockY() && !blockedStepUp;
            return;
        }

        if (outsideBounds && !elevated) {
            moveGoal = new BlockPos(
                    MathHelper.clamp(feet.getX(), MineBounds.MIN_X, MineBounds.MAX_X),
                    MineBounds.MIN_Y,
                    MathHelper.clamp(feet.getZ(), MineBounds.MIN_Z, MineBounds.MAX_Z)
            );
            wantJump = false;
            return;
        }

        moveGoal = null;
        wantJump = false;
    }

    private boolean wouldBreakSupport(BlockPos hit) {
        if (mc.player == null || hit == null) return false;
        int feetY = mc.player.getBlockY();
        if (feetY <= MineBounds.MIN_Y + 1) return false;
        Box box = mc.player.getBoundingBox();
        int minPx = MathHelper.floor(box.minX + 0.01);
        int maxPx = MathHelper.floor(box.maxX - 0.01);
        int minPz = MathHelper.floor(box.minZ + 0.01);
        int maxPz = MathHelper.floor(box.maxZ - 0.01);
        int supportY = feetY - 1;
        if (hit.getY() > feetY) return false;
        for (int px = minPx; px <= maxPx; px++) {
            for (int pz = minPz; pz <= maxPz; pz++) {
                if (!MineBounds.containsBlock(px, supportY, pz)) continue;
                if (Math.abs(hit.getX() - px) <= 1 && Math.abs(hit.getZ() - pz) <= 1) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean wouldBreakSupportFrom(BlockPos hit, int standX, int standY, int standZ) {
        if (hit == null || standY <= MineBounds.MIN_Y + 1) return false;
        int supportY = standY - 1;
        if (!MineBounds.containsBlock(standX, supportY, standZ)) return false;
        if (hit.getY() > standY) return false;
        return Math.abs(hit.getX() - standX) <= 1 && Math.abs(hit.getZ() - standZ) <= 1;
    }

    private BlockHitResult checkBreakableLos(Vec3d eye, Vec3d point, double currentReach) {
        if (eye.squaredDistanceTo(point) > currentReach * currentReach) return null;
        BlockHitResult hit = raycast(eye, point);
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) return null;
        if (!canBreak(mc.world, hit.getBlockPos())) return null;
        if (eye.squaredDistanceTo(hit.getPos()) > currentReach * currentReach) return null;
        return hit;
    }

    private BlockPos findRouteObstruction(BlockPos next) {
        List<BlockPos> clear = new ArrayList<>(3);
        if (next.getY() > mc.player.getBlockY()) {
            clear.add(mc.player.getBlockPos().up(2));
        }
        clear.add(next.up());
        clear.add(next);
        for (BlockPos block : clear) {
            if (!passable(block) && canBreak(mc.world, block)) {
                return block;
            }
        }
        return null;
    }

    private BlockPos findUpcomingObstruction() {
        int limit = Math.min(route.size(), routeIndex + 3);
        for (int i = routeIndex + 1; i < limit; i++) {
            BlockPos cell = pos(route.get(i));
            if (!passable(cell.up()) && canBreak(mc.world, cell.up())) return cell.up();
            if (!passable(cell) && canBreak(mc.world, cell)) return cell;
        }
        return null;
    }

    private BlockPos pickSmoothWalkGoal() {
        BlockPos base = pos(route.get(routeIndex));
        BlockPos best = base;
        int baseY = base.getY();
        int limit = Math.min(route.size(), routeIndex + 3);
        for (int i = routeIndex + 1; i < limit; i++) {
            BlockPos candidate = pos(route.get(i));
            if (candidate.getY() != baseY) break;
            if (!passable(candidate) || !passable(candidate.up())) break;
            if (!PathFinder.isStandable(mc.world, candidate.down())) break;
            best = candidate;
        }
        return best;
    }

    private void tickAimAndContinuousBreak(double currentReach) {
        NavRotationController rotation = NavigationManager.getInstance().getRotationController();
        if (aimPoint != null) {
            rotation.lookAt(aimPoint);
            rotation.updateMining();
        }

        if (mc.options != null) {
            mc.options.sprintKey.setPressed(true);
        }

        BlockHitResult lookHit = raycastLook(currentReach);
        if (lookHit != null && lookHit.getType() == HitResult.Type.BLOCK
                && canBreak(mc.world, lookHit.getBlockPos())
                && !wouldBreakSupport(lookHit.getBlockPos())
                && mc.player.getEyePos().squaredDistanceTo(lookHit.getPos()) <= currentReach * currentReach) {
            noHitTicks = 0;
            if (mc.options != null) {
                mc.options.attackKey.setPressed(true);
            }
            BlockPos hitBlock = lookHit.getBlockPos();
            BlockState hitState = mc.world.getBlockState(hitBlock);
            equipBulldozerOrBestTool(hitState);
            mc.crosshairTarget = lookHit;
            if (mc.interactionManager != null) {
                mc.interactionManager.updateBlockBreakingProgress(hitBlock, lookHit.getSide());
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        } else {
            if (lookHit != null && lookHit.getType() == HitResult.Type.BLOCK && wouldBreakSupport(lookHit.getBlockPos())) {
                if (mc.options != null) mc.options.attackKey.setPressed(false);
            } else if (mc.options != null) {
                mc.options.attackKey.setPressed(true);
            }
            if (aimPos != null) {
                noHitTicks++;
            }
        }
    }

    private void equipBulldozerOrBestTool(BlockState state) {
        if (mc.player == null) return;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isIn(ItemTags.PICKAXES) && isBulldozerStack(stack)) {
                if (mc.player.getInventory().getSelectedSlot() != i) {
                    NavInventory.selectHotbarSlot(i);
                }
                return;
            }
        }
        this.equipBestTool(state);
    }

    private static boolean isBulldozerStack(ItemStack stack) {
        try {
            String components = stack.getComponents().toString();
            if (components != null && components.toLowerCase(Locale.ROOT).contains("бульдозер")) return true;
        } catch (Throwable ignored) {
        }
        try {
            String name = stack.getName().getString();
            if (name != null && name.toLowerCase(Locale.ROOT).contains("бульдозер")) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    private BlockPos resolveBulldozerAim(Vec3d eye, BlockPos raw, double currentReach) {
        if (raw == null || mc.world == null || mc.player == null) return raw;
        int feetY = mc.player.getBlockY();
        int y = raw.getY();

        if (feetY > MineBounds.MIN_Y + 2) {
            // Mining from top of ceiling: aim at the side of y-1 if exposed and safe to wipe 3 layers at once.
            if (y == feetY - 1) {
                BlockPos below = raw.down();
                if (canBreak(mc.world, below) && !wouldBreakSupport(below) && canHitSideFace(eye, below, currentReach)) {
                    return below;
                }
            }
            return raw;
        }

        int clampedFeetY = MathHelper.clamp(feetY, MineBounds.MIN_Y, MineBounds.MAX_Y);
        if (y == clampedFeetY) {
            BlockPos above = raw.up();
            if (canBreak(mc.world, above) && canHitSideFace(eye, above, currentReach)) {
                return above;
            }
            return raw;
        }

        if (y == clampedFeetY + 2) {
            BlockPos below = raw.down();
            BlockPos floor = raw.down(2);
            if (canBreak(mc.world, below) && canBreak(mc.world, floor) && canHitSideFace(eye, below, currentReach)) {
                return below;
            }
        }

        if (y == clampedFeetY + 3) {
            BlockPos above = raw.up();
            if (canBreak(mc.world, above) && canHitSideFace(eye, above, currentReach)) {
                return above;
            }
        }

        return raw;
    }

    private boolean canHitSideFace(Vec3d eye, BlockPos pos, double currentReach) {
        double hDist = Math.hypot(pos.getX() + 0.5 - eye.x, pos.getZ() + 0.5 - eye.z);
        if (hDist <= 0.65) return false;
        Vec3d center = Vec3d.ofCenter(pos);
        if (eye.squaredDistanceTo(center) > currentReach * currentReach) {
            return true;
        }
        BlockHitResult hit = raycast(eye, center);
        return hit.getType() == HitResult.Type.BLOCK
                && hit.getBlockPos().equals(pos)
                && hit.getSide().getAxis().isHorizontal();
    }

    private Vec3d bestAimPoint(Vec3d eye, BlockPos block, double currentReach) {
        Vec3d center = Vec3d.ofCenter(block);
        if (eye.squaredDistanceTo(center) <= currentReach * currentReach) {
            return center;
        }
        double cy = MathHelper.clamp(eye.y, block.getY() + 0.25, block.getY() + 0.75);
        Vec3d adjusted = new Vec3d(block.getX() + 0.5, cy, block.getZ() + 0.5);
        return eye.squaredDistanceTo(adjusted) <= currentReach * currentReach ? adjusted : center;
    }

    private boolean isTargetValid(BlockPos pos) {
        if (pos == null || mc.world == null || !mc.world.isChunkLoaded(pos)) return false;
        if (!canBreak(mc.world, pos)) return false;
        if (wanted == null) return true;
        if (blacklist != null && blacklist.contains(pos)) return false;
        if (tempSkipped.contains(pos)) return false;
        return wanted.test(pos, mc.world.getBlockState(pos));
    }

    private boolean selectNextTarget() {
        if (wanted == null) return false;
        BlockPos next = selectTarget(mc.world, mc.player, wanted, blacklist, tempSkipped);
        if (next == null && !tempSkipped.isEmpty()) {
            tempSkipped.clear();
            next = selectTarget(mc.world, mc.player, wanted, blacklist, tempSkipped);
        }
        if (next == null) return false;
        switchTarget(next);
        return true;
    }

    private void switchTarget(BlockPos next) {
        target = next.toImmutable();
        route = List.of();
        path = List.of();
        routeIndex = 0;
        planCooldown = 0;
        emptyPlanStreak = 0;
        targetTicks = 0;
        noHitTicks = 0;
    }

    private void skipStalledTarget(BlockPos pos, boolean permanentForCycle) {
        if (pos == null) return;
        BlockPos immutable = pos.toImmutable();
        tempSkipped.add(immutable);
        if (permanentForCycle && blacklist != null) {
            blacklist.add(immutable);
        }
    }

    private boolean shouldSwitchTarget(BlockPos current, BlockPos candidate) {
        int feetY = MathHelper.clamp(mc.player.getBlockY(), MineBounds.MIN_Y, MineBounds.SURFACE_Y);
        Vec3d playerPos = mc.player.getEntityPos();
        double yawRad = Math.toRadians(effectiveLookYaw(mc.player));
        double lookX = -Math.sin(yawRad);
        double lookZ = Math.cos(yawRad);
        boolean erida = hasEridaSphere(mc.player);
        long currKey = scoreCandidate(mc.world, current, feetY, playerPos, lookX, lookZ, erida);
        long candKey = scoreCandidate(mc.world, candidate, feetY, playerPos, lookX, lookZ, erida);
        int currTier = (int) (currKey >>> 32);
        int candTier = (int) (candKey >>> 32);
        if (candTier < currTier) return true;
        if (candTier > currTier) return false;
        int currScore = (int) currKey;
        int candScore = (int) candKey;
        return candScore + 1500 < currScore;
    }

    public static BlockPos selectTarget(World world, PlayerEntity player,
                                        BiPredicate<BlockPos, BlockState> wanted,
                                        Set<BlockPos> blacklist, Set<BlockPos> skipped) {
        if (world == null || player == null || wanted == null) return null;
        int feetY = MathHelper.clamp(player.getBlockY(), MineBounds.MIN_Y, MineBounds.SURFACE_Y);
        Vec3d playerPos = player.getEntityPos();
        double yawRad = Math.toRadians(effectiveLookYaw(player));
        double lookX = -Math.sin(yawRad);
        double lookZ = Math.cos(yawRad);

        boolean erida = hasEridaSphere(player);
        BlockPos.Mutable scan = new BlockPos.Mutable();
        BlockPos bestPos = null;
        long bestKey = Long.MAX_VALUE;

        for (int y = MineBounds.MIN_Y; y <= MineBounds.MAX_Y; y++) {
            for (int x = MineBounds.MIN_X; x <= MineBounds.MAX_X; x++) {
                for (int z = MineBounds.MIN_Z; z <= MineBounds.MAX_Z; z++) {
                    scan.set(x, y, z);
                    if (!world.isChunkLoaded(scan)) continue;
                    if (blacklist != null && blacklist.contains(scan)) continue;
                    if (skipped != null && skipped.contains(scan)) continue;
                    BlockState state = world.getBlockState(scan);
                    if (!isBreakableState(world, scan, state) || !wanted.test(scan, state)) continue;

                    long key = scoreCandidate(world, scan, feetY, playerPos, lookX, lookZ, erida);
                    if (key < bestKey) {
                        bestKey = key;
                        bestPos = scan.toImmutable();
                    }
                }
            }
        }
        return bestPos;
    }

    private static long scoreCandidate(World world, BlockPos pos, int feetY, Vec3d playerPos,
                                       double lookX, double lookZ, boolean erida) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();

        double dx = x + 0.5 - playerPos.x;
        double dyPlayer = y + 0.5 - playerPos.y;
        double dz = z + 0.5 - playerPos.z;
        double hDist = Math.hypot(dx, dz);
        double dist = Math.sqrt(dx * dx + dyPlayer * dyPlayer + dz * dz);

        double dot = hDist > 0.2 ? (dx * lookX + dz * lookZ) / hDist : 1.0;
        double turnPenalty = (1.0 - dot) * TURN_WEIGHT;

        boolean aboveBreakable = y + 1 <= MineBounds.MAX_Y && canBreak(world, x, y + 1, z);
        boolean belowBreakable = y - 1 >= MineBounds.MIN_Y && canBreak(world, x, y - 1, z);
        int maxDirectDy = erida ? 5 : 4;

        int tier;
        double bonus = 0.0;

        if (feetY >= MineBounds.MAX_Y - 2) {
            // Elevated on top of ceiling/rim: prioritize blocks >= 2 away horizontally so 3x3 never breaks our own support!
            int px = MathHelper.floor(playerPos.x);
            int pz = MathHelper.floor(playerPos.z);
            boolean unsafeUnderFeet = wouldBreakSupportFrom(pos, px, feetY, pz);
            if (unsafeUnderFeet) {
                tier = 5;
            } else if (y >= feetY - 3) {
                tier = (y == feetY - 1 && !aboveBreakable) ? 1 : 2;
                if (hasHorizontalAir(world, x, y, z)) bonus -= 1.0;
                if (belowBreakable) bonus -= 0.4;
                if (hDist <= (erida ? 3.8 : 2.8) && hDist >= 1.8) bonus -= 0.8;
            } else {
                tier = 4;
            }
        } else {
            boolean floorColumnSolid = canBreak(world, x, feetY, z)
                    || (feetY + 1 <= MineBounds.MAX_Y && canBreak(world, x, feetY + 1, z));

            if (y == feetY) {
                if (!aboveBreakable) {
                    tier = hDist <= ORPHAN_BOTTOM_IMMEDIATE_DIST ? 0 : 1;
                    bonus = -0.6;
                } else {
                    tier = 2;
                }
            } else if (y == feetY + 1) {
                tier = 1;
                if (belowBreakable) bonus -= 1.5;
                if (aboveBreakable) bonus -= 0.4;
                if (hasHorizontalAir(world, x, y, z)) bonus -= 0.7;
            } else if (y < feetY) {
                tier = 1;
            } else {
                int dy = y - feetY;
                if (floorColumnSolid) {
                    tier = 3;
                } else if (dy <= maxDirectDy || dist <= (erida ? 4.1 : 3.1)) {
                    tier = 1;
                    if (dy == 2) {
                        bonus -= 0.9;
                    } else if (dy == 4 && belowBreakable && hasHorizontalAir(world, x, y, z)) {
                        bonus -= 1.5;
                    } else {
                        bonus -= Math.max(0.0, 0.5 - (dy - 3) * 0.2);
                    }
                } else {
                    tier = 4 + Math.max(0, dy - maxDirectDy);
                }
            }
        }

        int packedScore = Math.max(0, (int) Math.round((dist + turnPenalty + bonus + 20.0) * 1000.0));
        return (((long) tier) << 32) | (packedScore & 0xFFFFFFFFL);
    }

    private static boolean hasHorizontalAir(World world, int x, int y, int z) {
        return isAirOrPassable(world, x + 1, y, z)
                || isAirOrPassable(world, x - 1, y, z)
                || isAirOrPassable(world, x, y, z + 1)
                || isAirOrPassable(world, x, y, z - 1);
    }

    private static boolean isAirOrPassable(World world, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!world.isChunkLoaded(pos)) return false;
        BlockState state = world.getBlockState(pos);
        return state.getCollisionShape(world, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    private void plan(double currentReach, boolean advanceClose) {
        BlockPos rawStart = mc.player.getBlockPos();
        BlockPos start = (!passable(rawStart) && PathFinder.isStandable(mc.world, rawStart))
                ? rawStart.up()
                : rawStart;
        boolean elevatedMode = start.getY() >= MineBounds.MAX_Y - 3 && target.getY() >= MineBounds.MAX_Y - 3;
        int minElevatedY = Math.max(MineBounds.MAX_Y - 3, Math.min(start.getY(), target.getY()) - 1);

        MiningRoutePlanner.Grid grid = new MiningRoutePlanner.Grid() {
            @Override
            public boolean contains(MiningRoutePlanner.Cell cell) {
                int minY = elevatedMode ? minElevatedY : MineBounds.MIN_Y - 2;
                int maxY = elevatedMode ? MineBounds.SURFACE_Y + 2 : MineBounds.SURFACE_Y;
                int margin = elevatedMode ? 4 : 3;
                boolean inWorkArea = cell.x() >= MineBounds.MIN_X - margin && cell.x() <= MineBounds.MAX_X + margin
                        && cell.z() >= MineBounds.MIN_Z - margin && cell.z() <= MineBounds.MAX_Z + margin
                        && cell.y() >= minY && cell.y() <= maxY;
                return (inWorkArea || cell.equals(cell(start))) && mc.world.isChunkLoaded(pos(cell));
            }

            @Override
            public double breakCost(MiningRoutePlanner.Cell cell) {
                BlockPos block = pos(cell);
                if (!mc.world.isChunkLoaded(block)) return Double.POSITIVE_INFINITY;
                if (passable(block)) return 0;
                if (elevatedMode) return Double.POSITIVE_INFINITY;
                if (!canBreak(mc.world, block)) return Double.POSITIVE_INFINITY;
                return 0.6 + mc.world.getBlockState(block).getHardness(mc.world, block) * 0.25;
            }

            @Override
            public boolean supports(MiningRoutePlanner.Cell cell) {
                BlockPos block = pos(cell);
                return mc.world.isChunkLoaded(block) && PathFinder.isStandable(mc.world, block);
            }
        };

        double closeRadiusSq = Math.min(2.1, currentReach * 0.6);
        closeRadiusSq *= closeRadiusSq;
        final double maxGoalSq = advanceClose && target.getY() <= start.getY() + 2 ? closeRadiusSq : currentReach * currentReach;

        route = MiningRoutePlanner.find(grid, cell(start), cell(target), point -> {
            if (!elevatedMode && !MineBounds.containsFeet(point.x(), point.y(), point.z())) return false;
            if (elevatedMode && wouldBreakSupportFrom(target, point.x(), point.y(), point.z())) return false;
            Vec3d eye = new Vec3d(point.x() + 0.5, point.y() + mc.player.getStandingEyeHeight(), point.z() + 0.5);
            Vec3d aim = bestAimPoint(eye, target, currentReach);
            if (eye.squaredDistanceTo(aim) > maxGoalSq) return false;
            BlockHitResult hit = raycast(eye, aim);
            return hit == null || hit.getType() != HitResult.Type.BLOCK || canBreak(mc.world, hit.getBlockPos());
        }, 6000);
        routeIndex = Math.min(1, route.size());

        List<PathNode> renderNodes = new ArrayList<>(route.size());
        PathNode prev = null;
        for (int i = 0; i < route.size(); i++) {
            BlockPos p = pos(route.get(i));
            MovementType type = prev == null ? MovementType.WALK
                    : p.getY() > prev.getPos().getY() ? MovementType.JUMP_UP
                    : p.getY() < prev.getPos().getY() ? MovementType.FALL_DOWN : MovementType.WALK;
            PathNode node = new PathNode(p, prev, i, route.size() - 1 - i, type);
            renderNodes.add(node);
            prev = node;
        }
        path = renderNodes;
    }

    private boolean reached(BlockPos pos) {
        return Math.abs(mc.player.getY() - pos.getY()) < 0.85
                && mc.player.getEntityPos().squaredDistanceTo(pos.getX() + 0.5, mc.player.getY(), pos.getZ() + 0.5) < 0.35;
    }

    private boolean passable(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        if (!state.getFluidState().isEmpty()) return false;
        var shape = state.getCollisionShape(mc.world, pos);
        if (shape.isEmpty()) return true;
        if (!MineBounds.containsBlock(pos.getX(), pos.getY(), pos.getZ()) && shape.getMax(Direction.Axis.Y) <= 0.6) {
            BlockPos above = pos.up();
            return mc.world.getBlockState(above).getCollisionShape(mc.world, above).isEmpty();
        }
        return false;
    }

    private static boolean canBreak(World world, int x, int y, int z) {
        return canBreak(world, new BlockPos(x, y, z));
    }

    private static boolean canBreak(World world, BlockPos pos) {
        if (!MineBounds.containsBlock(pos.getX(), pos.getY(), pos.getZ())
                || !world.isChunkLoaded(pos)) return false;
        return isBreakableState(world, pos, world.getBlockState(pos));
    }

    private static boolean isBreakableState(World world, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getHardness(world, pos) >= 0 && state.getFluidState().isEmpty();
    }

    private BlockHitResult raycast(Vec3d eye, Vec3d end) {
        return mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, mc.player));
    }

    private static float effectiveLookYaw(PlayerEntity player) {
        if (RotationController.INSTANCE != null && RotationController.INSTANCE.hasActiveRotation()) {
            return RotationController.INSTANCE.getRotation().getYaw();
        }
        return player != null ? player.getYaw() : 0.0F;
    }

    private BlockHitResult raycastLook(double currentReach) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d rotVec;
        if (RotationController.INSTANCE != null && RotationController.INSTANCE.hasActiveRotation()) {
            rotVec = RotationController.INSTANCE.getRotation().toVector();
        } else {
            rotVec = mc.player.getRotationVec(1.0F);
        }
        Vec3d end = eye.add(rotVec.x * currentReach, rotVec.y * currentReach, rotVec.z * currentReach);
        return raycast(eye, end);
    }

    @Override
    public void afterMoveInput(NavMoveInput input) {
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
        float moveYaw = RotationController.INSTANCE != null
                ? RotationController.INSTANCE.getMoveRotation().getYaw()
                : mc.player.getYaw();
        if (moveGoal == null) {
            MineMovement.steer(input, 0, 0, moveYaw);
            return;
        }

        double dx = moveGoal.getX() + 0.5 - mc.player.getX();
        double dz = moveGoal.getZ() + 0.5 - mc.player.getZ();
        double hDist = Math.hypot(dx, dz);
        if (hDist < 0.15) {
            MineMovement.steer(input, 0, 0, moveYaw);
            return;
        }

        BlockPos feet = mc.player.getBlockPos();
        boolean elevated = feet.getY() > MineBounds.MIN_Y + 1 && climbRoute == null;
        boolean allowExitBounds = climbRoute != null || elevated || !MineBounds.containsFeet(moveGoal.getX(), moveGoal.getY(), moveGoal.getZ());
        boolean insideNow = MineBounds.containsFeet(feet.getX(), feet.getY(), feet.getZ());
        BlockPos nextStep = BlockPos.ofFloored(mc.player.getX() + (dx / hDist) * 0.55, feet.getY(), mc.player.getZ() + (dz / hDist) * 0.55);
        if (!allowExitBounds && insideNow && !MineBounds.containsFeet(nextStep.getX(), nextStep.getY(), nextStep.getZ())) {
            MineMovement.steer(input, 0, 0, moveYaw);
            return;
        }

        // When elevated on the ceiling/rim, refuse to step off into a deep drop.
        if (elevated && !PathFinder.isStandable(mc.world, nextStep.down())) {
            boolean safeOneBlockDrop = nextStep.getY() - 1 >= MineBounds.MAX_Y - 3
                    && PathFinder.isStandable(mc.world, nextStep.down(2));
            if (!safeOneBlockDrop) {
                MineMovement.steer(input, 0, 0, moveYaw);
                return;
            }
        }

        boolean onStep = PathFinder.isStepBlock(mc.world, feet) || PathFinder.isStepBlock(mc.world, feet.down());
        boolean stepCollisionJump = mc.player.horizontalCollision
                && moveGoal.getY() > mc.player.getY() + 0.15
                && passable(BlockPos.ofFloored(mc.player.getX(), mc.player.getY() + 2.0, mc.player.getZ()));
        boolean jump = ((wantJump && !onStep) || stepCollisionJump)
                && (mc.player.isOnGround() || mc.player.isTouchingWater() || mc.player.isClimbing());
        boolean canSprint = climbRoute == null
                && !elevated
                && mc.player.getHungerManager().getFoodLevel() > 6
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                && !mc.player.isUsingItem();

        MineMovement.steer(input, dx, dz, moveYaw, jump, canSprint);
        if (input.isSprint() && (!mc.player.horizontalCollision || mc.player.collidedSoftly)) {
            mc.player.setSprinting(true);
        }
    }

    @Override
    public boolean isFinished() {
        return finished;
    }

    @Override
    public void onStop() {
        aimPos = null;
        aimPoint = null;
        moveGoal = null;
        wantJump = false;
        climbRoute = null;
        if (mc.options != null) {
            mc.options.sprintKey.setPressed(false);
        }
        super.onStop();
    }

    @Override
    public String getStatus() {
        if (climbRoute != null) return "Лезет по лестнице наверх";
        return aimPos != null ? "Копает " + aimPos.toShortString() : "Идёт к " + (target != null ? target.toShortString() : "цели");
    }

    @Override
    public List<PathNode> getPath() {
        return path;
    }

    private static BlockPos pos(MiningRoutePlanner.Cell cell) {
        return new BlockPos(cell.x(), cell.y(), cell.z());
    }

    private static MiningRoutePlanner.Cell cell(BlockPos pos) {
        return new MiningRoutePlanner.Cell(pos.getX(), pos.getY(), pos.getZ());
    }
}
