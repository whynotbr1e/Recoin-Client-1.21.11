package ru.recoin.common.util.wardentest;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntToDoubleFunction;

/** The first configured anarchy remains the base even when the farm moves. */
public final class WardenRoute {
    private List<Integer> servers = List.of();
    private final Set<Integer> surveyed = new HashSet<>();
    private int target = -1;
    private long lastSwitch;

    public void reset() {
        target = -1;
        surveyed.clear();
        lastSwitch = 0;
    }

    public int configure(String input, int current) {
        var ids = new LinkedHashSet<Integer>();
        for (String token : input.split("[\\s,;]+")) {
            if (token.isEmpty()) continue;
            int id = Integer.parseInt(token);
            if (!Class_ee6601c2.字慦.contains(id)) throw new IllegalArgumentException(token);
            ids.add(id);
        }
        if (ids.isEmpty()) throw new NumberFormatException();
        servers = List.copyOf(ids);
        surveyed.retainAll(ids);
        if (!ids.contains(target)) target = ids.contains(current) ? current : servers.getFirst();
        return servers.getFirst();
    }

    public List<Integer> servers() { return servers; }
    public int target() { return target; }

    public boolean switchIfEarlier(int current, double seconds, long now, IntToDoubleFunction remaining) {
        if (servers.size() < 2 || target != current) return false;
        surveyed.add(current);
        if (seconds <= 7 || now - lastSwitch < 30_000) return false;
        int next = -1;
        double best = seconds - 5;
        for (int id : servers) {
            if (id == current) continue;
            double candidate = surveyed.contains(id) ? remaining.applyAsDouble(id) : 0;
            if (candidate < best) {
                best = candidate;
                next = id;
            }
        }
        if (next < 0) return false;
        target = next;
        lastSwitch = now;
        return true;
    }
}
