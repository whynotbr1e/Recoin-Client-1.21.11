package ru.recoin.implement.features.modules.render.cosmetics.custom;

import org.joml.Matrix3f;
import org.joml.Vector3f;

public final class UserCosmeticMesh {
    public static final int[][] FACES = {
            {0, 4, 6, 2},
            {1, 3, 7, 5},
            {0, 1, 5, 4},
            {2, 6, 7, 3},
            {0, 2, 3, 1},
            {4, 5, 7, 6}
    };
    private static final float[] FACE_NORMALS = {
            -1.0F, 0.0F, 0.0F,
            1.0F, 0.0F, 0.0F,
            0.0F, -1.0F, 0.0F,
            0.0F, 1.0F, 0.0F,
            0.0F, 0.0F, -1.0F,
            0.0F, 0.0F, 1.0F
    };
    public static final int[][] EDGES = {
            {0, 1}, {1, 3}, {3, 2}, {2, 0},
            {4, 5}, {5, 7}, {7, 6}, {6, 4},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };

    public final float[] corners = new float[24];
    public final float[] normals = new float[18];
    private final Matrix3f rotation = new Matrix3f();
    private final Vector3f vector = new Vector3f();

    public void build(UserCube cube) {
        rotation.identity()
                .rotateZ((float) Math.toRadians(cube.rotZ))
                .rotateY((float) Math.toRadians(cube.rotY))
                .rotateX((float) Math.toRadians(cube.rotX));
        float centerX = cube.centerX();
        float centerY = cube.centerY();
        float centerZ = cube.centerZ();
        float halfX = cube.sizeX * 0.5F;
        float halfY = cube.sizeY * 0.5F;
        float halfZ = cube.sizeZ * 0.5F;
        for (int corner = 0; corner < 8; corner++) {
            vector.set((corner & 1) != 0 ? halfX : -halfX, (corner & 2) != 0 ? halfY : -halfY, (corner & 4) != 0 ? halfZ : -halfZ);
            rotation.transform(vector);
            corners[corner * 3] = centerX + vector.x;
            corners[corner * 3 + 1] = centerY + vector.y;
            corners[corner * 3 + 2] = centerZ + vector.z;
        }
        for (int face = 0; face < 6; face++) {
            vector.set(FACE_NORMALS[face * 3], FACE_NORMALS[face * 3 + 1], FACE_NORMALS[face * 3 + 2]);
            rotation.transform(vector);
            normals[face * 3] = vector.x;
            normals[face * 3 + 1] = vector.y;
            normals[face * 3 + 2] = vector.z;
        }
    }
}
