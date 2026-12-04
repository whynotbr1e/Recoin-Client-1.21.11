package ru.recoin.common.util.warden;

public final class WardenLootPolicy {
    private WardenLootPolicy() {}

    public static int chestTier(long remaining, double distanceSquared) {
        if (remaining <= 0L && distanceSquared <= 25.0D) return 0;
        if (remaining > 0L && remaining <= 5_000L && distanceSquared <= 144.0D) return 1;
        if (remaining <= 0L && distanceSquared <= 144.0D) return 2;
        if (remaining > 0L && remaining <= 15_000L && distanceSquared <= 625.0D) return 3;
        if (remaining <= 0L) return 4;
        return remaining < 45_000L ? 5 : -1;
    }

    public static int depositThreshold(String priority, boolean inPvp) {
        int base = inPvp ? 20 : 8;
        double multiplier = "Низкий".equals(priority) ? 1.5D : "Высокий".equals(priority) ? 0.8D : 1.0D;
        return (int) (base * multiplier);
    }
}
