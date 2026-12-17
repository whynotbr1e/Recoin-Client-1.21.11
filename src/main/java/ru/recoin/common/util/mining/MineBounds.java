package ru.recoin.common.util.mining;

/** Inclusive block coordinates of the SpookyTime mine. */
public final class MineBounds {
    public static final int MIN_X = 69, MAX_X = 89;
    public static final int MIN_Z = -9, MAX_Z = 11;
    // F3 reports feet at 76 on the floor and 85 on the unmined surface.
    public static final int MIN_Y = 76, MAX_Y = 84;
    public static final int SURFACE_Y = MAX_Y + 1;
    public static final int CENTER_X = (MIN_X + MAX_X) / 2;
    public static final int CENTER_Y = (MIN_Y + MAX_Y) / 2;
    public static final int CENTER_Z = (MIN_Z + MAX_Z) / 2;

    private MineBounds() {}

    public static boolean containsFeet(int x, int y, int z) {
        return x >= MIN_X && x <= MAX_X && z >= MIN_Z && z <= MAX_Z
                && y >= MIN_Y && y <= SURFACE_Y;
    }

    public static boolean containsBlock(int x, int y, int z) {
        return y <= MAX_Y && containsFeet(x, y, z);
    }
}
