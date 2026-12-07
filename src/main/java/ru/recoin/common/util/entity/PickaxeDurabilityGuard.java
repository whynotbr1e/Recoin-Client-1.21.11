package ru.recoin.common.util.entity;

public final class PickaxeDurabilityGuard {
    private PickaxeDurabilityGuard() {}

    public static boolean shouldStop(int maxDamage, int damage, double minimumPercent) {
        if (maxDamage <= 0 || minimumPercent <= 0) return false;
        long remaining = Math.max(0L, (long) maxDamage - damage);
        // Include the threshold without rounding a 3.9% pickaxe down to 3%.
        return remaining * 100.0 <= maxDamage * minimumPercent;
    }
}
