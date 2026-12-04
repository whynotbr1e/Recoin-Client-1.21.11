package ru.recoin.common.navigation.control;

public final class NavPathSafety {
    @FunctionalInterface
    public interface SpaceProbe {
        boolean clear(double x, double y, double z);
    }

    private NavPathSafety() {}

    public static boolean canJumpOnto(double collisionHeight) {
        return collisionHeight > 0.0 && collisionHeight <= 1.001;
    }

    public static boolean canTraverse(double fromX, double fromY, double fromZ,
                                      double toX, double toY, double toZ, SpaceProbe probe) {
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        int steps = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) / 0.15));
        for (int step = 1; step <= steps; step++) {
            double progress = (double) step / steps;
            if (!probe.clear(fromX + dx * progress, fromY + dy * progress, fromZ + dz * progress)) return false;
        }
        return true;
    }
}
