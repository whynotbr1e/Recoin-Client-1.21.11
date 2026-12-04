package ru.recoin.common.util.warden;

import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;

public final class WardenTimerCache {
    private static final Map<Integer, Map<BlockPos, Long>> TIMERS = new HashMap<>();
    private static final Map<Integer, Map<BlockPos, Long>> SNAPSHOTS = new HashMap<>();
    private static long nextExpiry = Long.MAX_VALUE;

    private WardenTimerCache() {
    }

    public static synchronized void update(int anarchy, BlockPos pos, long expiresAt) {
        if (pos != null && expiresAt > System.currentTimeMillis()) {
            Map<BlockPos, Long> timers = TIMERS.computeIfAbsent(anarchy, ignored -> new HashMap<>());
            Long previous = timers.get(pos);
            if (previous == null || Math.abs(previous - expiresAt) > 5000L) {
                timers.put(pos.toImmutable(), expiresAt);
                SNAPSHOTS.remove(anarchy);
                nextExpiry = Math.min(nextExpiry, expiresAt);
            }
        }
    }

    public static synchronized long remaining(int anarchy, BlockPos pos, long now) {
        return Math.max(0L, TIMERS.getOrDefault(anarchy, Map.of()).getOrDefault(pos, 0L) - now);
    }

    public static synchronized void remove(int anarchy, BlockPos pos) {
        Map<BlockPos, Long> timers = TIMERS.get(anarchy);
        if (timers != null && timers.remove(pos) != null) {
            SNAPSHOTS.remove(anarchy);
            if (timers.isEmpty()) TIMERS.remove(anarchy);
        }
    }

    public static synchronized Map<BlockPos, Long> snapshot(int anarchy, long now) {
        if (now >= nextExpiry) pruneExpired(now);
        Map<BlockPos, Long> timers = TIMERS.get(anarchy);
        return timers == null ? Map.of() : SNAPSHOTS.computeIfAbsent(anarchy, ignored -> Map.copyOf(timers));
    }

    private static void pruneExpired(long now) {
        nextExpiry = Long.MAX_VALUE;
        var worlds = TIMERS.entrySet().iterator();
        while (worlds.hasNext()) {
            var world = worlds.next();
            var timers = world.getValue().values().iterator();
            boolean changed = false;
            while (timers.hasNext()) {
                long expiry = timers.next();
                if (expiry <= now) {
                    timers.remove();
                    changed = true;
                } else {
                    nextExpiry = Math.min(nextExpiry, expiry);
                }
            }
            if (changed) SNAPSHOTS.remove(world.getKey());
            if (world.getValue().isEmpty()) worlds.remove();
        }
    }
}
