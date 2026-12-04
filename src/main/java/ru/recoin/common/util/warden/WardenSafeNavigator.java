package ru.recoin.common.util.warden;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.other.BaritoneCompat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WardenSafeNavigator implements QuickImports {
    private BlockPos goal;
    private int radius;
    private ClientWorld world;
    private List<WardenPathfinder.Point> path = List.of();
    private int index;
    private BlockPos issuedGoal;
    private long replanAt;
    private long commandAt;

    public static boolean canStand(BlockPos pos) {
        if (mc.world == null || !mc.world.isChunkLoaded(pos)) return false;
        return !Double.isNaN(standOffset(pos)) && clear(pos, standOffset(pos));
    }

    public static Vec3d standingPosition(BlockPos pos) {
        if (mc.world == null || !mc.world.isChunkLoaded(pos)) return null;
        double offset = standOffset(pos);
        return !Double.isNaN(offset) && clear(pos, offset)
                ? pos.toBottomCenterPos().add(0.0D, offset, 0.0D) : null;
    }

    private static double standOffset(BlockPos pos) {
        if (mc.world == null) return Double.NaN;
        var current = mc.world.getBlockState(pos).getCollisionShape(mc.world, pos);
        double partialTop = Double.NaN;
        for (var box : current.getBoundingBoxes()) {
            if (box.minX <= 0.45D && box.maxX >= 0.55D
                    && box.minZ <= 0.45D && box.maxZ >= 0.55D
                    && box.minY <= 0.01D && box.maxY > 0.01D && box.maxY < 0.99D) {
                partialTop = Math.max(Double.isNaN(partialTop) ? 0.0D : partialTop, box.maxY);
            }
        }
        if (!Double.isNaN(partialTop)) return partialTop;

        BlockPos below = pos.down();
        var support = mc.world.getBlockState(below).getCollisionShape(mc.world, below);
        for (var box : support.getBoundingBoxes()) {
            if (box.minX <= 0.45D && box.maxX >= 0.55D
                    && box.minZ <= 0.45D && box.maxZ >= 0.55D
                    && box.maxY >= 0.99D) return 0.0D;
        }
        return Double.NaN;
    }

    private static boolean clear(BlockPos pos, double offset) {
        if (mc.world == null || !mc.world.isChunkLoaded(pos)) return false;
        if (!mc.world.getFluidState(pos).isEmpty() || !mc.world.getFluidState(pos.up()).isEmpty()) return false;
        Box body = new Box(pos.getX() + 0.19D, pos.getY() + offset + 0.001D, pos.getZ() + 0.19D,
                pos.getX() + 0.81D, pos.getY() + offset + 1.801D, pos.getZ() + 0.81D);
        return mc.world.isSpaceEmpty(mc.player, body);
    }

    public static boolean canTraverse(BlockPos from, BlockPos to) {
        if (Math.abs(from.getX() - to.getX()) + Math.abs(from.getZ() - to.getZ()) != 1
                || Math.abs(from.getY() - to.getY()) > 1) return false;
        double fromOffset = standOffset(from);
        double toOffset = standOffset(to);
        if (Double.isNaN(fromOffset) || Double.isNaN(toOffset)) return false;
        double fromY = from.getY() + fromOffset;
        double toY = to.getY() + toOffset;
        if (Math.abs(fromY - toY) > 1.01D || !clear(from, fromOffset) || !clear(to, toOffset)) return false;
        double bodyY = Math.max(fromY, toY);
        Box sweep = new Box(Math.min(from.getX(), to.getX()) + 0.19D, bodyY + 0.001D,
                Math.min(from.getZ(), to.getZ()) + 0.19D, Math.max(from.getX(), to.getX()) + 0.81D,
                bodyY + 1.801D, Math.max(from.getZ(), to.getZ()) + 0.81D);
        return mc.world.isSpaceEmpty(mc.player, sweep);
    }

    public void moveTo(Object baritone, BlockPos goal, int radius, long now) {
        if (goal == null) return;
        if (!goal.equals(this.goal) || radius != this.radius || world != mc.world) {
            reset();
            this.goal = goal.toImmutable();
            this.radius = radius;
            world = mc.world;
            BaritoneCompat.cancelPathing(baritone);
        }
        tick(baritone, now);
    }

    public void tick(Object baritone, long now) {
        if (goal == null || baritone == null || mc.player == null || mc.world != world) return;
        if (mc.currentScreen != null || mc.player.isUsingItem()) return;
        List<BlockPos> actual = BaritoneCompat.getPathPositions(baritone);
        int actualIndex = Math.max(0, BaritoneCompat.getPathPositionIndex(baritone));
        for (int i = actualIndex; i < Math.min(actual.size(), actualIndex + 5); i++) {
            BlockPos next = actual.get(i);
            if ((!next.equals(mc.player.getBlockPos()) && !canStand(next))
                    || i > actualIndex && !canTraverse(actual.get(i - 1), next)) {
                BaritoneCompat.cancelPathing(baritone);
                path = List.of();
                issuedGoal = null;
                replanAt = now + 300L;
                return;
            }
        }
        while (index < path.size() && reached(path.get(index))) index++;
        if (index >= path.size()) {
            if (now < replanAt) return;
            plan();
            replanAt = now + 1_000L;
        }
        if (index >= path.size()) return;
        int waypointIndex = Math.min((index / 4 + 1) * 4, path.size() - 1);
        BlockPos next = blockPos(path.get(waypointIndex));
        if (!canStand(next)) {
            BaritoneCompat.cancelPathing(baritone);
            path = List.of();
            issuedGoal = null;
            return;
        }
        if (!next.equals(issuedGoal) || now >= commandAt && !BaritoneCompat.isPathing(baritone)) {
            BaritoneCompat.goBlock(baritone, next);
            issuedGoal = next;
            commandAt = now + 750L;
        }
    }

    private void plan() {
        Map<WardenPathfinder.Point, Boolean> standable = new HashMap<>();
        WardenPathfinder.Terrain terrain = new WardenPathfinder.Terrain() {
            @Override
            public boolean canStand(WardenPathfinder.Point point) {
                return standable.computeIfAbsent(point, p -> WardenSafeNavigator.canStand(blockPos(p)));
            }

            @Override
            public boolean canTraverse(WardenPathfinder.Point from, WardenPathfinder.Point to) {
                return WardenSafeNavigator.canTraverse(blockPos(from), blockPos(to));
            }
        };
        BlockPos start = mc.player.getBlockPos();
        path = WardenPathfinder.find(point(start), point(goal), radius, terrain, 6_000);
        index = path.size() > 1 ? 1 : path.size();
        issuedGoal = null;
    }

    private boolean reached(WardenPathfinder.Point point) {
        double dx = mc.player.getX() - point.x() - 0.5D;
        double dz = mc.player.getZ() - point.z() - 0.5D;
        double offset = standOffset(blockPos(point));
        return dx * dx + dz * dz < 0.25D && !Double.isNaN(offset)
                && Math.abs(mc.player.getY() - point.y() - offset) < 0.2D;
    }

    private static WardenPathfinder.Point point(BlockPos pos) {
        return new WardenPathfinder.Point(pos.getX(), pos.getY(), pos.getZ());
    }

    private static BlockPos blockPos(WardenPathfinder.Point point) {
        return new BlockPos(point.x(), point.y(), point.z());
    }

    public void reset() {
        goal = issuedGoal = null;
        world = null;
        path = List.of();
        index = 0;
        replanAt = commandAt = 0L;
    }
}
