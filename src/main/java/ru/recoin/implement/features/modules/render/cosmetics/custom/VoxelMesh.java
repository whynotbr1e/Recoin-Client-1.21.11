package ru.recoin.implement.features.modules.render.cosmetics.custom;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;

import java.util.Arrays;

public final class VoxelMesh {
    public static final int SIZE_X = 48;
    public static final int SIZE_Y = 64;
    public static final int SIZE_Z = 16;
    public static final int MAX_VOXELS = 8192;
    public static final int[][] DIRECTIONS = {
            {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}
    };
    public static final int[][][] FACE_CORNERS = {
            {{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}},
            {{1, 0, 1}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}},
            {{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}},
            {{0, 1, 1}, {1, 1, 1}, {1, 1, 0}, {0, 1, 0}},
            {{1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {1, 1, 0}},
            {{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}}
    };

    private final float[] positions;
    private final int[] colors;
    private final byte[] faces;
    private final int quads;
    public final int gripX;
    public final int gripY;
    public final int gripZ;
    public final float minX;
    public final float minY;
    public final float minZ;
    public final float maxX;
    public final float maxY;
    public final float maxZ;

    private VoxelMesh(float[] positions, int[] colors, byte[] faces, int quads, int[] grip, int[] bounds) {
        this.positions = positions;
        this.colors = colors;
        this.faces = faces;
        this.quads = quads;
        this.gripX = grip[0];
        this.gripY = grip[1];
        this.gripZ = grip[2];
        this.minX = bounds[0];
        this.minY = bounds[1];
        this.minZ = bounds[2];
        this.maxX = bounds[3];
        this.maxY = bounds[4];
        this.maxZ = bounds[5];
    }

    public static int index(int x, int y, int z) {
        return (y * SIZE_Z + z) * SIZE_X + x;
    }

    public static boolean inside(int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < SIZE_X && y < SIZE_Y && z < SIZE_Z;
    }

    public static int[] toGrid(int[] voxels) {
        int[] grid = new int[SIZE_X * SIZE_Y * SIZE_Z];
        if (voxels == null) return grid;
        for (int i = 0; i + 3 < voxels.length; i += 4) {
            if (inside(voxels[i], voxels[i + 1], voxels[i + 2])) {
                grid[index(voxels[i], voxels[i + 1], voxels[i + 2])] = voxels[i + 3] | 0xFF000000;
            }
        }
        return grid;
    }

    public static int[] fromGrid(int[] grid) {
        int count = 0;
        for (int value : grid) if (value != 0) count++;
        int[] voxels = new int[count * 4];
        int offset = 0;
        for (int y = 0; y < SIZE_Y; y++) {
            for (int z = 0; z < SIZE_Z; z++) {
                for (int x = 0; x < SIZE_X; x++) {
                    int value = grid[index(x, y, z)];
                    if (value == 0) continue;
                    voxels[offset++] = x;
                    voxels[offset++] = y;
                    voxels[offset++] = z;
                    voxels[offset++] = value;
                }
            }
        }
        return voxels;
    }

    public static int[] autoGrip(int[] grid, boolean weapon) {
        int[] bounds = bounds(grid);
        if (bounds[3] <= bounds[0]) return new int[]{SIZE_X / 2, weapon ? 2 : SIZE_Y / 2, SIZE_Z / 2};
        int centerX = (bounds[0] + bounds[3] - 1) / 2;
        int centerZ = (bounds[2] + bounds[5] - 1) / 2;
        if (!weapon) return new int[]{centerX, (bounds[1] + bounds[4] - 1) / 2, centerZ};
        int bottom = bounds[1];
        long sumX = 0;
        long sumZ = 0;
        int found = 0;
        for (int z = 0; z < SIZE_Z; z++) {
            for (int x = 0; x < SIZE_X; x++) {
                if (grid[index(x, bottom, z)] == 0) continue;
                sumX += x;
                sumZ += z;
                found++;
            }
        }
        int gripX = found == 0 ? centerX : (int) (sumX / found);
        int gripZ = found == 0 ? centerZ : (int) (sumZ / found);
        return new int[]{gripX, Math.min(bounds[4] - 1, bottom + 3), gripZ};
    }

    public static VoxelMesh build(UserCosmetic cosmetic) {
        int[] grid = toGrid(cosmetic.voxels);
        int[] grip = cosmetic.grip != null && cosmetic.grip.length == 3 ? cosmetic.grip : autoGrip(grid, cosmetic.type.isWeapon());
        float[] positions = new float[4096 * 12];
        int[] colors = new int[4096];
        byte[] faces = new byte[4096];
        int quads = 0;
        for (int y = 0; y < SIZE_Y; y++) {
            for (int z = 0; z < SIZE_Z; z++) {
                for (int x = 0; x < SIZE_X; x++) {
                    int color = grid[index(x, y, z)];
                    if (color == 0) continue;
                    for (int face = 0; face < 6; face++) {
                        int nx = x + DIRECTIONS[face][0];
                        int ny = y + DIRECTIONS[face][1];
                        int nz = z + DIRECTIONS[face][2];
                        if (inside(nx, ny, nz) && grid[index(nx, ny, nz)] != 0) continue;
                        if (quads == colors.length) {
                            positions = Arrays.copyOf(positions, positions.length * 2);
                            colors = Arrays.copyOf(colors, colors.length * 2);
                            faces = Arrays.copyOf(faces, faces.length * 2);
                        }
                        int offset = quads * 12;
                        for (int corner = 0; corner < 4; corner++) {
                            int[] c = FACE_CORNERS[face][corner];
                            positions[offset + corner * 3] = x + c[0];
                            positions[offset + corner * 3 + 1] = y + c[1];
                            positions[offset + corner * 3 + 2] = z + c[2];
                        }
                        colors[quads] = color;
                        faces[quads] = (byte) face;
                        quads++;
                    }
                }
            }
        }
        return new VoxelMesh(Arrays.copyOf(positions, quads * 12), Arrays.copyOf(colors, quads),
                Arrays.copyOf(faces, quads), quads, grip, bounds(grid));
    }

    public boolean isEmpty() {
        return quads == 0;
    }

    public void emit(MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay) {
        for (int quad = 0; quad < quads; quad++) {
            int[] normal = DIRECTIONS[faces[quad]];
            int color = colors[quad];
            int offset = quad * 12;
            for (int corner = 0; corner < 4; corner++) {
                consumer.vertex(entry, positions[offset + corner * 3], positions[offset + corner * 3 + 1], positions[offset + corner * 3 + 2])
                        .color(color).texture(0.5F, 0.5F).overlay(overlay).light(light)
                        .normal(entry, normal[0], normal[1], normal[2]);
            }
        }
    }

    private static int[] bounds(int[] grid) {
        int minX = SIZE_X, minY = SIZE_Y, minZ = SIZE_Z, maxX = 0, maxY = 0, maxZ = 0;
        for (int y = 0; y < SIZE_Y; y++) {
            for (int z = 0; z < SIZE_Z; z++) {
                for (int x = 0; x < SIZE_X; x++) {
                    if (grid[index(x, y, z)] == 0) continue;
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    minZ = Math.min(minZ, z);
                    maxX = Math.max(maxX, x + 1);
                    maxY = Math.max(maxY, y + 1);
                    maxZ = Math.max(maxZ, z + 1);
                }
            }
        }
        if (maxX == 0) return new int[]{0, 0, 0, 0, 0, 0};
        return new int[]{minX, minY, minZ, maxX, maxY, maxZ};
    }
}
