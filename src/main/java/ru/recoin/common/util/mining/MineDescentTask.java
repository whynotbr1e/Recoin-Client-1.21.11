package ru.recoin.common.util.mining;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import ru.recoin.common.navigation.NavMoveInput;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.pathfinding.PathFinder;
import ru.recoin.common.navigation.tasks.GotoTask;

final class MineDescentTask extends GotoTask {
    private final MinecraftClient client = MinecraftClient.getInstance();
    private final BlockPos ladder;
    private final BlockPos edge;
    private boolean descending;

    private MineDescentTask(BlockPos top, BlockPos ladder, BlockPos edge) {
        super(top);
        this.ladder = ladder;
        this.edge = edge;
        walkingOnly();
        safe();
    }

    static MineDescentTask find(MineEntrance side) {
        var world = MinecraftClient.getInstance().world;
        if (world == null) return null;
        for (int offset : new int[]{0, -1, 1}) {
            for (int step = 0; step <= 2; step++) {
                int x = side.x + side.dx * step + side.dz * offset;
                int z = side.z + side.dz * step - side.dx * offset;
                BlockPos ladder = new BlockPos(x, MineBounds.MAX_Y, z);
                if (!world.isChunkLoaded(ladder) || !PathFinder.isClimbable(world, ladder)
                        || !PathFinder.isClimbable(world, ladder.down(4))) continue;
                BlockPos top = new BlockPos(x - side.dx, side.y, z - side.dz);
                BlockPos edge = new BlockPos(side.dx == 0 ? x : MineBounds.CENTER_X - side.dx * 11,
                        MineBounds.MIN_Y, side.dz == 0 ? z : MineBounds.CENTER_Z - side.dz * 11);
                return new MineDescentTask(top, ladder, edge);
            }
        }
        return null;
    }

    @Override
    public void onTick() {
        var player = client.player;
        if (player == null || descending) return;
        BlockPos pos = player.getBlockPos();
        boolean overLadder = pos.getX() == ladder.getX() && pos.getZ() == ladder.getZ();
        if (!overLadder) super.onTick();
        if (overLadder || super.isFinished()) {
            descending = true;
            NavigationManager.getInstance().getMovementController().reset();
            NavigationManager.getInstance().getRotationController().reset();
        }
    }

    @Override
    public boolean isFinished() {
        var player = client.player;
        return player == null || MineEntrance.atBottom(player.getBlockX(), player.getBlockY(), player.getBlockZ())
                && player.isOnGround();
    }

    @Override
    public void afterMoveInput(NavMoveInput input) {
        var player = client.player;
        if (!descending || player == null) return;
        // Hold the ladder column without jumping, then step off towards the ore face.
        BlockPos goal = player.getY() < MineBounds.MIN_Y + 0.35 ? edge : ladder;
        double dx = goal.getX() + 0.5 - player.getX();
        double dz = goal.getZ() + 0.5 - player.getZ();
        if (Math.hypot(dx, dz) < 0.22) dx = dz = 0;
        float moveYaw = ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.INSTANCE != null
                ? ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.INSTANCE.getMoveRotation().getYaw()
                : player.getYaw();
        MineMovement.steer(input, dx, dz, moveYaw);
    }
}
