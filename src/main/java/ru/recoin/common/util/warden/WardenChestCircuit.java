package ru.recoin.common.util.warden;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WardenChestCircuit<K> {
    public record Candidate<K>(K key, long remainingMs, double distanceSquared) {}

    private final Map<K, Long> visited = new HashMap<>();
    private final Map<K, Long> deferred = new HashMap<>();

    public K choose(List<Candidate<K>> candidates, long now) {
        return candidates.stream().filter(candidate -> deferred.getOrDefault(candidate.key(), 0L) <= now)
                .min(Comparator.<Candidate<K>>comparingLong(candidate -> visited.getOrDefault(candidate.key(), Long.MIN_VALUE))
                        .thenComparingLong(candidate -> Math.max(0L, candidate.remainingMs()))
                        .thenComparingDouble(Candidate::distanceSquared))
                .map(Candidate::key).orElse(null);
    }

    public void visit(K key, long now) {
        visited.put(key, now);
    }

    public void defer(K key, long now) {
        visit(key, now);
        deferred.put(key, now + 30000L);
    }

    public void clear() {
        visited.clear();
        deferred.clear();
    }

    public static boolean holdOpeningChest(long remainingMs, int attempts, double distanceSquared) {
        return remainingMs <= 10000L && attempts < 6 && distanceSquared <= 144.0;
    }
}
