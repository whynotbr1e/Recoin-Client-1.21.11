package ru.recoin.implement.features.modules.render.cosmetics.custom;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class UserCosmetic {
    public static final int MAX_CUBES = 256;

    public String name = "Без названия";
    public UserCosmeticType type = UserCosmeticType.SWORD;
    public float scale = 1.0F;
    public boolean hideSkin;
    public String model;
    public int[] voxels;
    public int[] grip;
    public List<UserCube> cubes = new ArrayList<>();
    private transient VoxelMesh mesh;

    public UserCosmetic() {
    }

    public UserCosmetic(String name, UserCosmeticType type) {
        this.name = name;
        this.type = type;
    }

    public UserCosmetic copy() {
        UserCosmetic copy = new UserCosmetic(name, type);
        copy.scale = scale;
        copy.hideSkin = hideSkin;
        copy.model = model;
        copy.voxels = voxels == null ? null : voxels.clone();
        copy.grip = grip == null ? null : grip.clone();
        for (UserCube cube : cubes) copy.cubes.add(cube.copy());
        return copy;
    }

    public boolean isImported() {
        return model != null;
    }

    public boolean isVoxel() {
        return voxels != null;
    }

    public VoxelMesh voxelMesh() {
        VoxelMesh current = mesh;
        if (current == null) {
            current = VoxelMesh.build(this);
            mesh = current;
        }
        return current;
    }

    public String displayName() {
        return UserCosmeticRepository.PREFIX + name;
    }

    boolean sanitize() {
        if (type == null) return false;
        if (name == null || name.isBlank()) name = type.getTitle();
        name = name.strip();
        if (name.length() > 32) name = name.substring(0, 32);
        if (model != null && (model.isBlank() || model.contains("..") || model.startsWith("/") || model.contains(":"))) model = null;
        if (!Float.isFinite(scale)) scale = 1.0F;
        scale = Math.max(0.1F, Math.min(4.0F, scale));
        if (voxels != null) voxels = VoxelMesh.fromGrid(VoxelMesh.toGrid(voxels));
        if (voxels != null && voxels.length > VoxelMesh.MAX_VOXELS * 4) voxels = Arrays.copyOf(voxels, VoxelMesh.MAX_VOXELS * 4);
        if (grip != null && (grip.length != 3 || !VoxelMesh.inside(grip[0], grip[1], grip[2]))) grip = null;
        if (cubes == null) cubes = new ArrayList<>();
        cubes.removeIf(cube -> cube == null);
        while (cubes.size() > MAX_CUBES) cubes.removeLast();
        for (UserCube cube : cubes) cube.sanitize();
        return true;
    }
}
