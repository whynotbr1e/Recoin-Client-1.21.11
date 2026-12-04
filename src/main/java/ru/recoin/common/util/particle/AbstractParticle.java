package ru.recoin.common.util.particle;

import ru.recoin.common.util.spatial.BlockCollisionGrid;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;

import java.awt.*;
import java.util.concurrent.ThreadLocalRandom;

public abstract class AbstractParticle {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();
    protected double x, y, z;
    protected double px, py, pz;

    protected float motionX, motionY, motionZ;

    protected float rotationAngle;
    protected float prevRotationAngle;
    protected float rotationSpeed;

    protected long time;
    protected float lifeTime;
    protected int age;
    protected int maxAge;

    protected Color color;
    protected float scale;

    protected float cachedAlpha = 1f;

    protected boolean isVisible = true;
    protected int ticksSinceLastUpdate = 0;

    protected int colorOffset;

    protected String physicsMode;
    protected boolean enableCollision;

    public AbstractParticle(double x, double y, double z, Color color, float rotationAngle, float rotationSpeed,
                           float lifeTime, float scale, String physicsMode, boolean enableCollision) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.px = x;
        this.py = y;
        this.pz = z;
        this.color = color;
        this.rotationAngle = rotationAngle;
        this.rotationSpeed = rotationSpeed;
        this.time = System.currentTimeMillis();
        this.lifeTime = lifeTime;
        this.scale = scale;
        this.physicsMode = physicsMode;
        this.enableCollision = enableCollision;

        this.colorOffset = ThreadLocalRandom.current().nextInt(3600);

        if (lifeTime > 0) {
            this.maxAge = (int) (lifeTime * 20);
            this.age = this.maxAge + ThreadLocalRandom.current().nextInt(21);
        } else {
            this.age = ThreadLocalRandom.current().nextInt(100, 201);
            this.maxAge = this.age;
        }
    }

    protected void initMotion(float speed) {
        boolean isDrop = "Fall".equals(physicsMode);
        boolean isEmerge = "Emerge".equals(physicsMode);

        ThreadLocalRandom random = ThreadLocalRandom.current();

        if (isDrop) {
            this.motionX = 0;
            this.motionY = (float) (random.nextDouble(-0.2, -0.05));
            this.motionZ = 0;
        } else if (isEmerge) {
            this.motionX = (float) (random.nextDouble(-0.2, 0.2));
            this.motionY = (float) (random.nextDouble(0.4, 0.7));
            this.motionZ = (float) (random.nextDouble(-0.2, 0.2));
        } else if ("Float".equals(physicsMode)) {
            this.motionX = (float) (random.nextDouble(-0.012, 0.012));
            this.motionY = (float) (random.nextDouble(-0.006, 0.006));
            this.motionZ = (float) (random.nextDouble(-0.012, 0.012));
        } else {
            this.motionX = (float) (random.nextDouble(-0.4, 0.4));
            this.motionY = (float) (random.nextDouble(-0.1, 0.1));
            this.motionZ = (float) (random.nextDouble(-0.4, 0.4));
        }
    }

    public boolean update(long currentTime, boolean isVisible) {
        return update(currentTime, isVisible, null);
    }

    public boolean update(long currentTime, boolean isVisible, BlockCollisionGrid collisionGrid) {
        this.isVisible = isVisible;

        if (!isVisible) {
            ticksSinceLastUpdate++;
            if (ticksSinceLastUpdate < 20) {
                return false;
            }
            age -= ticksSinceLastUpdate;
            ticksSinceLastUpdate = 0;
        } else {
            age--;
            ticksSinceLastUpdate = 0;
        }

        if (age < 0) {
            return true;
        }

        px = x;
        py = y;
        pz = z;

        if (enableCollision && collisionGrid != null && !"Float".equals(physicsMode)) {
            float[] repulsion = collisionGrid.calculateRepulsion((float) x, (float) y, (float) z);
            motionX += repulsion[0];
            motionY += repulsion[1];
            motionZ += repulsion[2];
        }

        if (enableCollision) {
            moveWithBlockCollision(collisionGrid);
        } else {
            x += motionX;
            y += motionY;
            z += motionZ;
        }

        motionX *= 0.9f;
        motionZ *= 0.9f;

        if ("Fly".equals(physicsMode)) {
            motionY *= 0.9f;
            motionY -= 0.001f;
        } else if ("Emerge".equals(physicsMode)) {
            motionY *= 0.85f;
        } else if ("Float".equals(physicsMode)) {
            motionY *= 0.96f;
        } else {
            motionY -= 0.001f;
        }

        prevRotationAngle = rotationAngle;
        rotationAngle += rotationSpeed;

        updateAlpha(currentTime);

        return false;
    }

    private void moveWithBlockCollision(BlockCollisionGrid collisionGrid) {
        if (!tryMove(collisionGrid, motionX, 0.0D, 0.0D)) {
            motionX = bounce(motionX, 0.45F);
        }

        if (!tryMove(collisionGrid, 0.0D, motionY, 0.0D)) {
            motionY = bounce(motionY, motionY < 0.0F ? 0.30F : 0.45F);
            motionX *= 0.65F;
            motionZ *= 0.65F;
        }

        if (!tryMove(collisionGrid, 0.0D, 0.0D, motionZ)) {
            motionZ = bounce(motionZ, 0.45F);
        }

        preventGroundPenetration();
    }

    private void preventGroundPenetration() {
        if (mc.world == null) return;
        net.minecraft.util.math.BlockPos blockPos = net.minecraft.util.math.BlockPos.ofFloored(x, y, z);
        net.minecraft.block.BlockState state = mc.world.getBlockState(blockPos);
        if (!state.isAir()) {
            net.minecraft.util.shape.VoxelShape shape = state.getCollisionShape(mc.world, blockPos);
            if (!shape.isEmpty()) {
                double topY = blockPos.getY() + shape.getMax(net.minecraft.util.math.Direction.Axis.Y);
                if (y < topY) {
                    y = topY + 0.01D;
                    if (motionY < 0.0F) motionY = 0.0F;
                }
            }
        }
    }

    private boolean tryMove(BlockCollisionGrid collisionGrid, double dx, double dy, double dz) {
        double nextX = x + dx;
        double nextY = y + dy;
        double nextZ = z + dz;

        if (collisionGrid != null && collisionGrid.hasCollision((float) nextX, (float) nextY, (float) nextZ)) {
            return false;
        }

        if (mc.world != null) {
            net.minecraft.util.math.BlockPos blockPos = net.minecraft.util.math.BlockPos.ofFloored(nextX, nextY, nextZ);
            net.minecraft.block.BlockState state = mc.world.getBlockState(blockPos);
            if (!state.isAir()) {
                net.minecraft.util.shape.VoxelShape shape = state.getCollisionShape(mc.world, blockPos);
                if (!shape.isEmpty()) {
                    for (net.minecraft.util.math.Box box : shape.getBoundingBoxes()) {
                        net.minecraft.util.math.Box offsetBox = box.offset(blockPos);
                        double margin = 0.02D;
                        if (nextX >= offsetBox.minX - margin && nextX <= offsetBox.maxX + margin
                                && nextY >= offsetBox.minY - margin && nextY <= offsetBox.maxY + margin
                                && nextZ >= offsetBox.minZ - margin && nextZ <= offsetBox.maxZ + margin) {
                            return false;
                        }
                    }
                }
            }
        }

        x = nextX;
        y = nextY;
        z = nextZ;
        return true;
    }

    private float bounce(float motion, float strength) {
        float bounced = -motion * strength;
        return Math.abs(bounced) < 0.0025F ? 0.0F : bounced;
    }

    protected void updateAlpha(long currentTime) {
        float life = maxAge <= 0 ? 0.0F : Math.max(0.0F, Math.min(1.0F, (float) age / (float) maxAge));
        cachedAlpha = life * life * (3.0F - 2.0F * life);
        if ("Float".equals(physicsMode)) {
            cachedAlpha *= Math.max(0.0F, Math.min(1.0F, (maxAge - age) / 20.0F));
        }
    }


    public abstract void render(MatrixStack matrixStack, long currentTime);

    public double getX() { return x; }
    public double getY() { return y; }
    public double getZ() { return z; }
    public double getPx() { return px; }
    public double getPy() { return py; }
    public double getPz() { return pz; }
    public long getTime() { return time; }
    public float getLifeTime() { return lifeTime; }
    public Color getColor() { return color; }
    public float getScale() { return scale; }

    public float getAlpha() { return cachedAlpha; }

    public int getColorOffset() { return colorOffset; }

    public boolean isVisible() { return isVisible; }
}
