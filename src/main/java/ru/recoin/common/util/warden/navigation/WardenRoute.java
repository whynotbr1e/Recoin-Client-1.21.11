package ru.recoin.common.util.warden.navigation;

import java.util.ArrayList;
import java.util.List;

public final class WardenRoute {
    private final List<Integer> anarchies = new ArrayList<>(2);

    public synchronized boolean add(int anarchy) {
        if (anarchy < 1 || anarchy > 999 || anarchies.size() >= 2 || anarchies.contains(anarchy)) return false;
        anarchies.add(anarchy);
        return true;
    }

    public synchronized boolean remove(int anarchy) { return anarchies.remove(Integer.valueOf(anarchy)); }
    public synchronized void clear() { anarchies.clear(); }
    public synchronized List<Integer> values() { return List.copyOf(anarchies); }
    public synchronized int base() { return anarchies.isEmpty() ? 0 : anarchies.getFirst(); }
    public synchronized int farm() { return anarchies.size() < 2 ? 0 : anarchies.get(1); }
    public synchronized boolean complete() { return anarchies.size() == 2; }

    public synchronized boolean allowsPotions(int currentAnarchy, boolean onArena, boolean farming) {
        return complete() && currentAnarchy == farm() && onArena && farming;
    }
}
