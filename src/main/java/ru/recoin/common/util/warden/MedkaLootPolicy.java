package ru.recoin.common.util.warden;

public final class MedkaLootPolicy {
    private MedkaLootPolicy() {}

    public static boolean pursuePot(double potDistanceSquared, double chestDistanceSquared,
                                    boolean chestReachable, long chestCooldown) {
        if (!Double.isFinite(potDistanceSquared)) return false;
        if (chestReachable && chestCooldown <= 250L) return false;
        return potDistanceSquared <= 144.0D || potDistanceSquared <= chestDistanceSquared
                || chestCooldown > 15_000L;
    }
}
