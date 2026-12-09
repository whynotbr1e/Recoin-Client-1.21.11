package ru.recoin.common.util.mining;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.pathfinding.MovementType;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.tasks.MineBlockTask;

import java.util.ArrayList;
import java.util.List;

public final class MineDigTask extends MineBlockTask {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final BlockPos target;
    private final double reach;
    private MineBlockTask breaking;
    private BlockPos breakingPos;
    private BlockPos walkingTo;
    private List<MiningRoutePlanner.Cell> route = List.of();
    private List<PathNode> path = List.of();
    private int routeIndex;
    private int cooldown;
    private boolean finished;

    public MineDigTask(BlockPos target, double reach) {
        super(target, reach);
        this.target = target.toImmutable();
        this.reach = reach;
    }

    @Override
    public void onStart() {
        finished = false;
        route = List.of();
        path = List.of();
        routeIndex = cooldown = 0;
    }

    @Override
    public void onTick() {
        if (mc.world == null || mc.player == null || mc.world.getBlockState(target).isAir()) {
            finished = true;
            return;
        }
        if (breaking != null) {
            if (!mc.world.getBlockState(breakingPos).isAir()) { breaking.onTick(); return; }
            breaking.onStop();
            breaking = null;
            cooldown = 0;
        }
        if (canReach(mc.player.getEyePos(), target)) { breakBlock(target); return; }
        if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(target)) <= reach * reach) {
            BlockHitResult hit = raycast(mc.player.getEyePos(), target);
            if (hit.getType() == HitResult.Type.BLOCK && canBreak(hit.getBlockPos())) {
                breakBlock(hit.getBlockPos());
                return;
            }
        }
        if (cooldown-- <= 0 || routeIndex >= route.size()) {
            cooldown = 15;
            plan();
        }
        while (routeIndex < route.size() && reached(pos(route.get(routeIndex)))) routeIndex++;
        if (routeIndex >= route.size()) return;
        BlockPos next = pos(route.get(routeIndex));
        List<BlockPos> clear = new ArrayList<>();
        if (next.getY() > mc.player.getBlockY()) clear.add(mc.player.getBlockPos().up(2));
        clear.add(next.up());
        clear.add(next);
        for (BlockPos obstruction : clear) {
            if (passable(obstruction)) continue;
            Vec3d eye = mc.player.getEyePos();
            BlockHitResult hit = raycast(eye, obstruction);
            if (hit.getType() == HitResult.Type.BLOCK && canBreak(hit.getBlockPos())
                    && eye.squaredDistanceTo(hit.getPos()) <= reach * reach) breakBlock(hit.getBlockPos());
            return;
        }
        var movement = NavigationManager.getInstance().getMovementController();
        if (!next.equals(walkingTo) || !movement.isActive() || movement.isStuck()) {
            walkingTo = next;
            BlockPos current = mc.player.getBlockPos();
            MovementType type = next.getY() > current.getY() ? MovementType.JUMP_UP
                    : next.getY() < current.getY() ? MovementType.FALL_DOWN : MovementType.WALK;
            path = List.of(new PathNode(current, null, 0, 1, MovementType.WALK),
                    new PathNode(next, null, 1, 0, type));
            movement.setPath(path);
        }
    }

    private void plan() {
        BlockPos start = mc.player.getBlockPos();
        MiningRoutePlanner.Grid grid = new MiningRoutePlanner.Grid() {
            @Override
            public boolean contains(MiningRoutePlanner.Cell cell) {
                return cell.x() >= -68 && cell.x() <= -48 && cell.y() >= 69 && cell.y() <= 79
                        && cell.z() >= 24 && cell.z() <= 44 && mc.world.isChunkLoaded(pos(cell));
            }
            @Override
            public double breakCost(MiningRoutePlanner.Cell cell) {
                BlockPos block = pos(cell);
                if (!mc.world.isChunkLoaded(block)) return Double.POSITIVE_INFINITY;
                if (passable(block)) return 0;
                if (!canBreak(block)) return Double.POSITIVE_INFINITY;
                return 2 + mc.world.getBlockState(block).getHardness(mc.world, block) * 1.5;
            }
            @Override
            public boolean supports(MiningRoutePlanner.Cell cell) {
                BlockPos block = pos(cell);
                return mc.world.isChunkLoaded(block) && mc.world.getBlockState(block).isSolidBlock(mc.world, block);
            }
        };
        route = MiningRoutePlanner.find(grid, cell(start), cell(target), point -> {
            Vec3d eye = new Vec3d(point.x() + 0.5, point.y() + mc.player.getStandingEyeHeight(), point.z() + 0.5);
            return eye.squaredDistanceTo(Vec3d.ofCenter(target)) <= reach * reach;
        }, 6000);
        routeIndex = Math.min(1, route.size());
        walkingTo = null;
    }

    private boolean reached(BlockPos pos) {
        return Math.abs(mc.player.getY() - pos.getY()) < 0.65
                && mc.player.getEntityPos().squaredDistanceTo(pos.getX() + 0.5, mc.player.getY(), pos.getZ() + 0.5) < 0.3;
    }

    private boolean passable(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        return state.getCollisionShape(mc.world, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    private boolean canBreak(BlockPos pos) {
        if (pos.getX() < -68 || pos.getX() > -48 || pos.getY() < 69 || pos.getY() > 78
                || pos.getZ() < 24 || pos.getZ() > 44 || !mc.world.isChunkLoaded(pos)) return false;
        BlockState state = mc.world.getBlockState(pos);
        return state.getHardness(mc.world, pos) >= 0 && state.getFluidState().isEmpty();
    }

    private BlockHitResult raycast(Vec3d eye, BlockPos block) {
        return mc.world.raycast(new RaycastContext(eye, Vec3d.ofCenter(block), RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, mc.player));
    }

    private boolean canReach(Vec3d eye, BlockPos block) {
        if (eye.squaredDistanceTo(Vec3d.ofCenter(block)) > reach * reach) return false;
        BlockHitResult hit = raycast(eye, block);
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(block);
    }

    private void breakBlock(BlockPos block) {
        if (!canBreak(block)) return;
        NavigationManager.getInstance().getMovementController().reset();
        breakingPos = block.toImmutable();
        breaking = new MineBlockTask(breakingPos, reach);
        breaking.onStart();
        breaking.onTick();
    }

    @Override
    public boolean isFinished() { return finished; }

    @Override
    public void onStop() {
        if (breaking != null) breaking.onStop();
        NavigationManager.getInstance().getMovementController().reset();
        mc.options.attackKey.setPressed(false);
        if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
    }

    @Override
    public String getStatus() { return breaking != null ? "Копает " + breakingPos.toShortString() : "Прокладывает путь к руде"; }

    @Override
    public List<PathNode> getPath() { return path; }

    private static BlockPos pos(MiningRoutePlanner.Cell cell) { return new BlockPos(cell.x(), cell.y(), cell.z()); }
    private static MiningRoutePlanner.Cell cell(BlockPos pos) { return new MiningRoutePlanner.Cell(pos.getX(), pos.getY(), pos.getZ()); }
}
