package ru.recoin.common.util.warden;

public final class WardenArea {
    public static final int MIN_X = -2070;
    public static final int MAX_X = -1921;
    public static final int MIN_Z = -2076;
    public static final int MAX_Z = -1929;
    public static final int MIN_Y = -60;
    public static final int MAX_Y = -35;
    public static final int CENTER_X = (MIN_X + MAX_X) >> 1;
    public static final int CENTER_Z = (MIN_Z + MAX_Z) >> 1;
    public static final int PATROL_RADIUS = 48;

    private WardenArea() {}

    public static boolean contains(int x, int z) {
        return x >= MIN_X && x <= MAX_X && z >= MIN_Z && z <= MAX_Z;
    }

    public static boolean containsChest(int x, int y, int z) {
        return contains(x, z) && y >= MIN_Y && y <= MAX_Y;
    }

    public static boolean containsPatrol(int x, int z) {
        return Math.abs(x - CENTER_X) <= PATROL_RADIUS && Math.abs(z - CENTER_Z) <= PATROL_RADIUS;
    }

    public static int clampPatrolX(int x) {
        return Math.clamp(x, CENTER_X - PATROL_RADIUS, CENTER_X + PATROL_RADIUS);
    }

    public static int clampPatrolZ(int z) {
        return Math.clamp(z, CENTER_Z - PATROL_RADIUS, CENTER_Z + PATROL_RADIUS);
    }
}
