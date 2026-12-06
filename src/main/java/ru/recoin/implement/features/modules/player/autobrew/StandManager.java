package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public class StandManager {
    private static final double RANGE_SQ = 64.0;
    private static final int RUNNING_BREW_TIME = 400;

    private final BrewTimings timings;
    private final List<BlockPos> stands = new ArrayList<>();
    private final Map<BlockPos, StandStatus> memory = new HashMap<>();
    private final Map<BlockPos, StandState> snapshots = new HashMap<>();
    private final Map<BlockPos, Long> cooldowns = new HashMap<>();
    private final Map<BlockPos, Long> startedAt = new HashMap<>();
    private BlockPos pending;
    private long pendingSince;
    private long lastClick;
    private BlockPos open;

    StandManager(BrewTimings timings) {
        this.timings = timings;
    }

    public void setStands(List<BlockPos> positions) {
        stands.clear();
        stands.addAll(positions);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        Predicate<BlockPos> gone = pos -> !mc.world.getBlockState(pos).isOf(Blocks.BREWING_STAND);
        snapshots.keySet().removeIf(gone);
        memory.keySet().removeIf(gone);
        cooldowns.keySet().removeIf(gone);
        startedAt.keySet().removeIf(gone);
    }

    public boolean hasStands() {
        return !stands.isEmpty();
    }

    public List<BlockPos> positions() {
        return stands;
    }

    public boolean available(BlockPos pos) {
        Long until = cooldowns.get(pos);
        return until == null || System.currentTimeMillis() >= until;
    }

    public void cooldown(BlockPos pos, long ms) {
        if (pos != null) cooldowns.put(pos.toImmutable(), System.currentTimeMillis() + ms);
    }

    private void expireRuns() {
        long now = System.currentTimeMillis();
        startedAt.entrySet().removeIf(entry -> {
            if (now - entry.getValue() < RUNNING_BREW_TIME * 50L + timings.responseTimeout()) return false;
            snapshots.remove(entry.getKey());
            memory.remove(entry.getKey());
            return true;
        });
    }

    private boolean hasVisibleBottles(BlockPos pos) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return false;
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isOf(Blocks.BREWING_STAND)) return false;
        return state.get(Properties.HAS_BOTTLE_0) || state.get(Properties.HAS_BOTTLE_1) || state.get(Properties.HAS_BOTTLE_2);
    }

    public boolean idleEmpty(StandState state) {
        return state.status == StandStatus.EMPTY && !hasVisibleBottles(state.pos);
    }

    public boolean hasOpen() {
        return open != null;
    }

    public List<StandState> states(BrewRecipe recipe) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<StandState> result = new ArrayList<>(stands.size());
        if (mc.player == null || mc.world == null) return result;
        expireRuns();
        for (BlockPos pos : stands) {
            if (mc.player.squaredDistanceTo(Vec3d.ofCenter(pos)) >= RANGE_SQ) continue;
            StandState state;
            if (pos.equals(open) && mc.player.currentScreenHandler instanceof BrewingStandScreenHandler handler) {
                state = BrewLogic.fromHandler(pos, handler, recipe, memory);
                snapshots.put(pos, state.copy());
            } else if (snapshots.containsKey(pos)) {
                state = snapshots.get(pos).copy();
                state.status = BrewLogic.classify(state, memory.getOrDefault(pos, StandStatus.EMPTY), recipe);
                memory.put(pos, state.status);
            } else {
                state = BrewLogic.fromWorld(mc.world, pos, memory, recipe, null, null);
            }
            if (state != null) result.add(state);
        }
        return result;
    }

    public StandState current(BrewRecipe recipe) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (open == null || mc.player == null || !(mc.player.currentScreenHandler instanceof BrewingStandScreenHandler handler)) {
            return null;
        }
        StandState state = BrewLogic.fromHandler(open, handler, recipe, memory);
        snapshots.put(open, state.copy());
        if (state.brewTime > 0) startedAt.putIfAbsent(open, System.currentTimeMillis());
        else startedAt.remove(open);
        return state;
    }

    public StandState next(BrewRecipe recipe, BrewCounts counts, List<StandState> states) {
        for (StandState state : states) {
            if (!available(state.pos)) continue;
            if (!snapshots.containsKey(state.pos) && hasVisibleBottles(state.pos)) return state;
            if (state.brewTime > 0) continue;
            if (BrewLogic.needsAction(state, counts, recipe)) return state;
        }
        return null;
    }

    public void onBrewFinished(BlockPos pos, BrewRecipe recipe) {
        if (!stands.contains(pos) && !snapshots.containsKey(pos)) return;
        startedAt.remove(pos);
        StandState snapshot = snapshots.get(pos);
        if (snapshot != null) {
            StandStatus status = BrewLogic.isRunning(snapshot.status) ? snapshot.status : memory.getOrDefault(pos, snapshot.status);
            BrewLogic.completeRun(snapshot, status, recipe);
            memory.put(pos, snapshot.status);
        } else {
            StandStatus status = memory.get(pos);
            if (status != null) memory.put(pos, BrewLogic.advance(status, recipe.size()));
        }
        cooldowns.remove(pos);
    }

    public void markStarted(BlockPos pos, StandState state, BrewRecipe recipe) {
        if (pos == null || state == null) return;
        StandState snapshot = state.copy();
        if (snapshot.brewTime <= 0 && !snapshot.ingredient.isEmpty()) snapshot.brewTime = RUNNING_BREW_TIME;
        snapshot.status = BrewLogic.classify(snapshot, memory.getOrDefault(pos, StandStatus.EMPTY), recipe);
        snapshots.put(pos.toImmutable(), snapshot);
        startedAt.put(pos.toImmutable(), System.currentTimeMillis());
        memory.put(pos.toImmutable(), snapshot.status);
        cooldowns.remove(pos);
    }

    public void markIdleVisit(BlockPos pos) {
        cooldown(pos, timings.retry.getInt());
    }

    public void markVisited(BlockPos pos) {
        if (pos == null) return;
        Long until = cooldowns.get(pos);
        long next = System.currentTimeMillis() + Math.max(timings.interact.getInt(), timings.screen.getInt());
        if (until == null || until < next) cooldowns.put(pos.toImmutable(), next);
    }

    public void setPending(BlockPos pos) {
        pending = pos == null ? null : pos.toImmutable();
        open = pending;
        pendingSince = System.currentTimeMillis();
        lastClick = pendingSince;
    }

    public boolean isPending() {
        return pending != null;
    }

    public BlockPos pending() {
        return pending;
    }

    public long pendingElapsed() {
        return System.currentTimeMillis() - pendingSince;
    }

    public boolean canRetryClick() {
        return System.currentTimeMillis() - lastClick >= Math.max(timings.interact.getInt(), timings.screen.getInt());
    }

    public void markClick() {
        lastClick = System.currentTimeMillis();
    }

    public void cancelPending() {
        pending = null;
        open = null;
    }

    public void onOpened() {
        pending = null;
    }

    public void onClosed() {
        pending = null;
        open = null;
    }

    public void reset() {
        stands.clear();
        memory.clear();
        snapshots.clear();
        cooldowns.clear();
        startedAt.clear();
        pending = null;
        open = null;
        pendingSince = 0L;
        lastClick = 0L;
    }
}
