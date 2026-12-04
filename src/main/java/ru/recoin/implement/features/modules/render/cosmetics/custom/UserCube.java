package ru.recoin.implement.features.modules.render.cosmetics.custom;

public final class UserCube {
    public String name = "Куб";
    public UserBone bone = UserBone.BODY;
    public float x;
    public float y;
    public float z;
    public float sizeX = 2.0F;
    public float sizeY = 2.0F;
    public float sizeZ = 2.0F;
    public float rotX;
    public float rotY;
    public float rotZ;
    public int color = 0xFFFFFFFF;
    public boolean glow;

    public UserCube() {
    }

    public UserCube(String name, UserBone bone, float x, float y, float z, float sizeX, float sizeY, float sizeZ, int color) {
        this.name = name;
        this.bone = bone;
        this.x = x;
        this.y = y;
        this.z = z;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.color = color;
    }

    public UserCube rotate(float rotX, float rotY, float rotZ) {
        this.rotX = rotX;
        this.rotY = rotY;
        this.rotZ = rotZ;
        return this;
    }

    public UserCube glowing() {
        this.glow = true;
        return this;
    }

    public UserCube copy() {
        UserCube copy = new UserCube(name, bone, x, y, z, sizeX, sizeY, sizeZ, color);
        copy.rotX = rotX;
        copy.rotY = rotY;
        copy.rotZ = rotZ;
        copy.glow = glow;
        return copy;
    }

    public float centerX() {
        return x + sizeX * 0.5F;
    }

    public float centerY() {
        return y + sizeY * 0.5F;
    }

    public float centerZ() {
        return z + sizeZ * 0.5F;
    }

    void sanitize() {
        if (name == null || name.isBlank()) name = "Куб";
        if (bone == null) bone = UserBone.BODY;
        sizeX = clampSize(sizeX);
        sizeY = clampSize(sizeY);
        sizeZ = clampSize(sizeZ);
        x = clampPosition(x);
        y = clampPosition(y);
        z = clampPosition(z);
    }

    private static float clampSize(float value) {
        return Float.isFinite(value) ? Math.max(0.05F, Math.min(64.0F, value)) : 1.0F;
    }

    private static float clampPosition(float value) {
        return Float.isFinite(value) ? Math.max(-64.0F, Math.min(64.0F, value)) : 0.0F;
    }
}
