package ru.recoin.common.util.other;

import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.pathfinding.NavGoal;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.pathfinding.goals.GoalBlock;
import ru.recoin.common.navigation.pathfinding.goals.GoalNear;
import ru.recoin.common.navigation.tasks.GotoTask;
import ru.recoin.common.navigation.tasks.MineBlockTask;
import ru.recoin.common.navigation.tasks.NavTask;
import ru.recoin.implement.features.modules.movement.Baritone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BaritoneCompat {
    private static final Map<String, Object> SETTINGS = new HashMap<>();

    static {
        SETTINGS.put("allowBreak", true);
        SETTINGS.put("allowPlace", true);
        SETTINGS.put("allowParkour", false);
        SETTINGS.put("allowParkourAscend", true);
        SETTINGS.put("allowParkourPlace", false);
        SETTINGS.put("allowInventory", false);
        SETTINGS.put("antiCheatCompatibility", true);
        SETTINGS.put("avoidance", false);
        SETTINGS.put("blockFreeLook", false);
        SETTINGS.put("smoothLook", false);
        SETTINGS.put("smoothLookTicks", 10);
        SETTINGS.put("randomLooking", 0.0);
        SETTINGS.put("turnSpeed", 0.0);
        SETTINGS.put("maxFallHeightNoWater", 3);
        SETTINGS.put("creative", false);
    }

    private BaritoneCompat() {
    }

    public static Object getPrimaryBaritone() {
        return NavigationManager.getInstance();
    }

    public static Boolean getBooleanSetting(String name) {
        Baritone module = Baritone.INSTANCE;
        if (module != null) {
            if (name.equals("allowSprint")) return module.sprint.isValue();
            if (name.equals("freeLook")) return module.freeLook.isValue();
        }
        Object value = SETTINGS.get(name);
        return value instanceof Boolean booleanValue ? booleanValue : null;
    }

    public static Integer getIntegerSetting(String name) {
        Object value = SETTINGS.get(name);
        return value instanceof Integer integerValue ? integerValue : null;
    }

    public static void setBooleanSetting(String name, boolean value) {
        setSetting(name, value);
    }

    public static void setSetting(String name, Object value) {
        Baritone module = Baritone.INSTANCE;
        if (module != null && value instanceof Boolean booleanValue) {
            if (name.equals("allowSprint")) {
                module.sprint.setValue(booleanValue);
                return;
            }
            if (name.equals("freeLook")) {
                module.freeLook.setValue(booleanValue);
                return;
            }
        }
        SETTINGS.put(name, value);
    }

    public static boolean listSettingContains(String name, Object value) {
        return SETTINGS.get(name) instanceof List<?> list && list.contains(value);
    }

    @SuppressWarnings("unchecked")
    public static boolean addToListSetting(String name, Object value) {
        if (value == null) return false;
        List<Object> list = (List<Object>) SETTINGS.computeIfAbsent(name, key -> new ArrayList<>());
        if (!list.contains(value)) list.add(value);
        return true;
    }

    public static void removeFromListSetting(String name, Object value) {
        if (SETTINGS.get(name) instanceof List<?> list) list.remove(value);
    }

    public static boolean goNear(Object baritone, BlockPos pos, int radius) {
        if (pos == null) return false;
        if (activeGoal() instanceof GoalNear near && near.getTarget().equals(pos) && near.getRadius() == radius) return true;
        return start(new GotoTask(new GoalNear(pos, radius), "Goto " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()));
    }

    public static boolean goBlock(Object baritone, BlockPos pos) {
        if (pos == null) return false;
        if (activeGoal() instanceof GoalBlock block && block.getTarget().equals(pos)) return true;
        return start(new GotoTask(pos));
    }

    public static boolean goXZ(Object baritone, int x, int z) {
        return start(new GotoTask(x, z));
    }

    public static boolean runAway(Object baritone, double distance, BlockPos... positions) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || positions == null || positions.length == 0) return false;
        Vec3d center = Vec3d.ZERO;
        for (BlockPos pos : positions) center = center.add(Vec3d.ofCenter(pos));
        center = center.multiply(1.0 / positions.length);
        Vec3d away = mc.player.getEntityPos().subtract(center).multiply(1.0, 0.0, 1.0);
        if (away.lengthSquared() < 1.0E-4) away = new Vec3d(1.0, 0.0, 0.0);
        Vec3d target = center.add(away.normalize().multiply(distance));
        BlockPos goal = BlockPos.ofFloored(target.x, mc.player.getY(), target.z);
        return start(new GotoTask(new GoalNear(goal, 3), "RunAway"));
    }

    public static void cancelPathing(Object baritone) {
        NavigationManager manager = NavigationManager.getInstance();
        manager.setPaused(false);
        if (manager.getCurrentTask() != null) manager.stopTask();
    }

    public static void cancelMining(Object baritone) {
        NavigationManager manager = NavigationManager.getInstance();
        if (manager.getCurrentTask() instanceof MineBlockTask) manager.stopTask();
    }

    public static boolean isPathing(Object baritone) {
        NavigationManager manager = NavigationManager.getInstance();
        return manager.isNavigating() && !manager.isPaused();
    }

    public static void pausePathing(Object baritone) {
        NavigationManager.getInstance().setPaused(true);
    }

    public static void resumePathing(Object baritone) {
        NavigationManager.getInstance().setPaused(false);
    }

    public static boolean isMining(Object baritone) {
        NavTask task = NavigationManager.getInstance().getCurrentTask();
        return task instanceof MineBlockTask && !task.isFinished();
    }

    public static boolean minePositions(Object baritone, Object block, List<BlockPos> positions) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || !(block instanceof Block target) || positions == null || positions.isEmpty()) return false;
        BlockPos closest = positions.stream()
                .filter(pos -> mc.world.getBlockState(pos).isOf(target))
                .min(Comparator.comparingDouble(pos -> pos.getSquaredDistance(mc.player.getEntityPos())))
                .orElse(null);
        if (closest == null) return false;
        double reach = Baritone.INSTANCE != null ? Baritone.INSTANCE.blockReach.getValue() : 3.6;
        return start(new MineBlockTask(closest, reach));
    }

    public static boolean isMineBlacklisted(Object baritone, BlockPos pos) {
        return false;
    }

    public static boolean lookAt(Object baritone, float yaw, float pitch) {
        NavigationManager manager = NavigationManager.getInstance();
        manager.getRotationController().setTarget(yaw, pitch);
        manager.getRotationController().update();
        return true;
    }

    public static List<BlockPos> getPathPositions(Object baritone) {
        List<BlockPos> positions = new ArrayList<>();
        for (PathNode node : NavigationManager.getInstance().getCurrentPath()) positions.add(node.getPos());
        return positions;
    }

    public static int getPathPositionIndex(Object baritone) {
        return NavigationManager.getInstance().getMovementController().getCurrentIndex();
    }

    private static NavGoal activeGoal() {
        NavTask task = NavigationManager.getInstance().getCurrentTask();
        return task instanceof GotoTask && !task.isFinished() ? task.getGoal() : null;
    }

    private static boolean start(NavTask task) {
        NavigationManager.getInstance().startTaskSilently(task);
        return true;
    }
}
