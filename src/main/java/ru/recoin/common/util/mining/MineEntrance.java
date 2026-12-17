package ru.recoin.common.util.mining;

import static ru.recoin.common.util.mining.MineBounds.*;

public enum MineEntrance {
    WEST(66, 86, 1, 1, 0),
    NORTH(79, 86, -12, 0, 1),
    EAST(92, 86, 1, -1, 0),
    SOUTH(79, 85, 13, 0, -1);

    public final int x, y, z, dx, dz;

    MineEntrance(int x, int y, int z, int dx, int dz) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.dx = dx;
        this.dz = dz;
    }

    public static boolean atBottom(int x, int y, int z) {
        if (y < MIN_Y - 1 || y > MIN_Y) return false;
        for (MineEntrance side : values()) {
            int across = Math.abs((x - side.x) * side.dz - (z - side.z) * side.dx);
            int depth = (x - CENTER_X) * side.dx + (z - CENTER_Z) * side.dz;
            if (across <= 2 && depth == -((MAX_X - MIN_X) / 2 + 1)) return true;
        }
        return false;
    }
}
