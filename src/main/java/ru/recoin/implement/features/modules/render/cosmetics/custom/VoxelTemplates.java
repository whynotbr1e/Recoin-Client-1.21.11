package ru.recoin.implement.features.modules.render.cosmetics.custom;

public final class VoxelTemplates {
    public static final String[] NAMES = {"Пустая", "Меч", "Коса", "Булава", "Тотем"};

    private static final int WOOD = 0xFF5A3A22;
    private static final int WOOD_LIGHT = 0xFF7A5232;
    private static final int GOLD = 0xFFE3B341;
    private static final int GOLD_DARK = 0xFFB0802A;
    private static final int STEEL = 0xFFC9D2DE;
    private static final int STEEL_LIGHT = 0xFFF2F6FA;
    private static final int STEEL_DARK = 0xFF8590A0;
    private static final int PURPLE = 0xFF7B3FE4;
    private static final int PURPLE_LIGHT = 0xFFB98CFF;
    private static final int PURPLE_DARK = 0xFF4A1F96;

    private VoxelTemplates() {
    }

    public static int[] create(int template) {
        int[] grid = new int[VoxelMesh.SIZE_X * VoxelMesh.SIZE_Y * VoxelMesh.SIZE_Z];
        switch (template) {
            case 1 -> sword(grid);
            case 2 -> scythe(grid);
            case 3 -> mace(grid);
            case 4 -> totem(grid);
            default -> {
            }
        }
        return VoxelMesh.fromGrid(grid);
    }

    public static UserCosmeticType type(int template, UserCosmeticType fallback) {
        return switch (template) {
            case 1, 2 -> UserCosmeticType.SWORD;
            case 3 -> UserCosmeticType.MACE;
            case 4 -> UserCosmeticType.TOTEM;
            default -> fallback;
        };
    }

    private static void sword(int[] grid) {
        box(grid, 23, 0, 7, 24, 1, 8, GOLD_DARK);
        for (int y = 2; y <= 10; y++) box(grid, 23, y, 7, 24, y, 8, y % 3 == 0 ? WOOD_LIGHT : WOOD);
        box(grid, 18, 11, 6, 29, 12, 9, GOLD);
        box(grid, 22, 11, 7, 25, 12, 8, GOLD_DARK);
        for (int y = 13; y <= 42; y++) {
            int half = y > 38 ? Math.max(0, 2 - (y - 39) / 2) : 2;
            box(grid, 24 - half, y, 7, 23 + half, y, 8, STEEL);
            set(grid, 24 - half, y, 7, STEEL_LIGHT);
            set(grid, 24 - half, y, 8, STEEL_LIGHT);
            set(grid, 23 + half, y, 7, STEEL_DARK);
            set(grid, 23 + half, y, 8, STEEL_DARK);
        }
        box(grid, 23, 13, 7, 24, 36, 8, STEEL_DARK);
    }

    private static void scythe(int[] grid) {
        for (int y = 0; y <= 46; y++) {
            int color = y % 6 == 0 ? WOOD_LIGHT : WOOD;
            box(grid, 30, y, 7, 31, y, 8, color);
        }
        box(grid, 29, 0, 6, 32, 1, 9, GOLD_DARK);
        box(grid, 29, 40, 6, 32, 42, 9, GOLD);
        for (int i = 0; i <= 26; i++) {
            float t = i / 26.0F;
            int x = 29 - i;
            int top = 47 + Math.round((float) Math.sin(t * Math.PI * 0.9) * 5.0F) - Math.round(t * t * 9.0F);
            int thickness = Math.max(1, Math.round(7.0F * (1.0F - t) + 1.0F));
            for (int k = 0; k < thickness; k++) {
                int y = top - k;
                int color = k == 0 ? PURPLE_LIGHT : k == thickness - 1 ? PURPLE_DARK : PURPLE;
                set(grid, x, y, 7, color);
                set(grid, x, y, 8, color);
            }
        }
        box(grid, 28, 43, 7, 33, 48, 8, PURPLE_DARK);
        box(grid, 30, 49, 7, 31, 50, 8, PURPLE_LIGHT);
    }

    private static void mace(int[] grid) {
        for (int y = 0; y <= 28; y++) box(grid, 23, y, 7, 24, y, 8, y % 5 == 0 ? WOOD_LIGHT : WOOD);
        box(grid, 22, 0, 6, 25, 1, 9, GOLD_DARK);
        box(grid, 22, 26, 6, 25, 28, 9, GOLD);
        float centerX = 23.5F;
        float centerY = 34.5F;
        float centerZ = 7.5F;
        for (int y = 28; y <= 41; y++) {
            for (int z = 1; z <= 14; z++) {
                for (int x = 17; x <= 30; x++) {
                    float dx = x - centerX;
                    float dy = y - centerY;
                    float dz = z - centerZ;
                    float distance = dx * dx + dy * dy + dz * dz;
                    if (distance <= 20.0F) set(grid, x, y, z, distance > 12.0F ? STEEL_DARK : STEEL);
                }
            }
        }
        box(grid, 23, 40, 7, 24, 43, 8, STEEL_LIGHT);
        box(grid, 16, 34, 7, 31, 35, 8, STEEL_LIGHT);
        box(grid, 23, 34, 0, 24, 35, 15, STEEL_LIGHT);
    }

    private static void totem(int[] grid) {
        int base = 20;
        box(grid, 20, base, 6, 27, base + 7, 9, GOLD);
        box(grid, 21, base + 4, 6, 22, base + 5, 6, 0xFF2FD39B);
        box(grid, 25, base + 4, 6, 26, base + 5, 6, 0xFF2FD39B);
        box(grid, 22, base + 1, 6, 25, base + 1, 6, GOLD_DARK);
        box(grid, 20, base - 10, 6, 27, base - 1, 9, GOLD);
        box(grid, 16, base - 6, 7, 19, base - 2, 8, GOLD_DARK);
        box(grid, 28, base - 6, 7, 31, base - 2, 8, GOLD_DARK);
        box(grid, 21, base - 14, 7, 22, base - 11, 8, GOLD_DARK);
        box(grid, 25, base - 14, 7, 26, base - 11, 8, GOLD_DARK);
        box(grid, 22, base - 8, 6, 25, base - 7, 6, 0xFF2FD39B);
    }

    private static void box(int[] grid, int x1, int y1, int z1, int x2, int y2, int z2, int color) {
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) set(grid, x, y, z, color);
            }
        }
    }

    private static void set(int[] grid, int x, int y, int z, int color) {
        if (VoxelMesh.inside(x, y, z)) grid[VoxelMesh.index(x, y, z)] = color;
    }
}
