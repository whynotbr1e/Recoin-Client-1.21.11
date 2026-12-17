package ru.recoin.common.util.mining;

import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.tasks.GotoTask;
import ru.recoin.common.navigation.tasks.MineBlockTask;
import ru.recoin.common.navigation.tasks.NavTask;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.implement.features.modules.movement.Baritone;

import java.util.Arrays;
import java.util.Set;

public final class MineNavigator {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final Mining mining = new Mining();
    private final Pathing pathing = new Pathing();
    private final Goals goals = new Goals();
    private final Input input = new Input();
    private NavTask ownedTask;
    private boolean allowBreak = true;
    private Boolean savedElytra;

    private NavigationManager manager() {
        if (BotSessions.isBackground()) BotSessions.contextBaritone(true);
        return NavigationManager.getInstance();
    }

    public Mining getMineProcess() { return mining; }
    public Pathing getPathingBehavior() { return pathing; }
    public Goals getCustomGoalProcess() { return goals; }
    public Input getInputOverrideHandler() { return input; }

    public void captureSettings() {
        if (savedElytra == null && !BotSessions.isBackground() && Baritone.INSTANCE != null) {
            savedElytra = Baritone.INSTANCE.elytra.isValue();
        }
    }

    public void configureMining() {
        if (!BotSessions.isBackground() && Baritone.INSTANCE != null) Baritone.INSTANCE.elytra.setValue(false);
    }

    public void restoreSettings() {
        if (savedElytra != null && Baritone.INSTANCE != null) Baritone.INSTANCE.elytra.setValue(savedElytra);
        savedElytra = null;
        allowBreak = true;
    }

    public void setAllowBreak(Boolean value) {
        allowBreak = value == null || value;
        if (!allowBreak) mining.cancel();
    }

    public MineEntrance descend(int skipped) {
        MineEntrance nearest = null;
        MineDescentTask route = null;
        double distance = Double.MAX_VALUE;
        for (MineEntrance side : MineEntrance.values()) {
            if ((skipped & (1 << side.ordinal())) != 0) continue;
            double candidate = mc.player.squaredDistanceTo(side.x + 0.5, side.y, side.z + 0.5);
            if (candidate >= distance) continue;
            MineDescentTask task = MineDescentTask.find(side);
            if (task != null) {
                nearest = side;
                route = task;
                distance = candidate;
            }
        }
        if (route != null) start(route);
        return nearest;
    }

    public void mine(Block[] blocks, Set<BlockPos> blacklist) {
        Set<Block> selected = Set.copyOf(Arrays.asList(blocks));
        mine((pos, state) -> selected.contains(state.getBlock()), blacklist);
    }

    public void mine(java.util.function.BiPredicate<BlockPos, net.minecraft.block.BlockState> wanted, Set<BlockPos> blacklist) {
        if (!allowBreak || mc.player == null || mc.world == null) return;
        BlockPos target = MineDigTask.selectTarget(mc.world, mc.player, wanted, blacklist, Set.of());
        double reach = MineDigTask.effectiveReach(mc.player);
        if (target != null) start(new MineDigTask(target, wanted, blacklist, reach));
    }

    public boolean isActivelyDigging() {
        return ownsTask() && ownedTask instanceof MineDigTask;
    }

    public boolean hasRecentDigProgress(long withinMillis) {
        return ownsTask() && ownedTask instanceof MineDigTask dig
                && System.currentTimeMillis() - dig.getLastProgressMillis() <= withinMillis;
    }

    private boolean ownsTask() {
        return ownedTask != null && manager().getCurrentTask() == ownedTask && !ownedTask.isFinished();
    }

    private void start(NavTask task) {
        ownedTask = task;
        manager().startTaskSilently(task);
    }

    public record GoalBlock(int x, int y, int z) { }

    public final class Mining {
        public boolean isActive() { return ownsTask() && ownedTask instanceof MineBlockTask; }
        public void cancel() { if (isActive()) pathing.cancelEverything(); }
    }

    public final class Pathing {
        public boolean isPathing() { return ownsTask() && !manager().isPaused(); }
        public void cancelEverything() {
            if (ownsTask()) manager().stopTask();
            ownedTask = null;
        }
    }

    public final class Goals {
        public boolean isActive() { return ownsTask(); }
        public void setGoalAndPath(GoalBlock goal) {
            if (mc.player == null || mc.world == null) return;
            BlockPos target = new BlockPos(goal.x(), goal.y(), goal.z());
            boolean mineBlock = MineBounds.containsBlock(target.getX(), target.getY(), target.getZ())
                    && !mc.world.getBlockState(target).getCollisionShape(mc.world, target).isEmpty();
            if (mineBlock) start(new MineDigTask(target, MineDigTask.effectiveReach(mc.player)));
            else start(new GotoTask(target).walkingOnly().sprinting());
        }
    }

    public final class Input {
        public void clearAllKeys() {
            mc.options.attackKey.setPressed(false);
            mc.options.useKey.setPressed(false);
            mc.options.sprintKey.setPressed(false);
            if (ownsTask()) manager().getMovementController().reset();
        }
    }
}
