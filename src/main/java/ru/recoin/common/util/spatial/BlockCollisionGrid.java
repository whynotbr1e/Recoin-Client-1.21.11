package ru.recoin.common.util.spatial;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

public class BlockCollisionGrid {
    private static final int UPDATE_INTERVAL = 5;
    private static final double MOVEMENT_THRESHOLD_SQUARED = 9.0D;
    private static final byte EMPTY = 1;
    private static final byte SOLID = 2;

    private final Long2ByteOpenHashMap collisionCache = new Long2ByteOpenHashMap();
    private final BlockPos.Mutable position = new BlockPos.Mutable();
    private final float collisionRadius;
    private final float repulsionStrength;
    private World world;
    private double centerX, centerY, centerZ;
    private int radius;
    private int ticksSinceUpdate;

    public BlockCollisionGrid(float collisionRadius, float repulsionStrength) {
        this.collisionRadius = collisionRadius;
        this.repulsionStrength = repulsionStrength;
    }

    public void updateBlocks(World world, double centerX, double centerY, double centerZ, int radius) {
        if (world == null) {
            clear();
            return;
        }
        int scanRadius = Math.min(radius, 40);
        double dx = this.centerX - centerX, dy = this.centerY - centerY, dz = this.centerZ - centerZ;
        if (this.world == world && this.radius == scanRadius && ++ticksSinceUpdate < UPDATE_INTERVAL
                && dx * dx + dy * dy + dz * dz < MOVEMENT_THRESHOLD_SQUARED) return;

        collisionCache.clear();
        ticksSinceUpdate = 0;
        this.world = world;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
        this.radius = scanRadius;
    }

    public float[] calculateRepulsion(float particleX, float particleY, float particleZ) {
        float[] force = {0.0F, 0.0F, 0.0F};
        if (world == null) return force;

        int minX = MathHelper.floor((double) particleX - collisionRadius);
        int maxX = MathHelper.floor((double) particleX + collisionRadius);
        int minY = MathHelper.floor((double) particleY - collisionRadius);
        int maxY = MathHelper.floor((double) particleY + collisionRadius);
        int minZ = MathHelper.floor((double) particleZ - collisionRadius);
        int maxZ = MathHelper.floor((double) particleZ + collisionRadius);
        double radiusSquared = collisionRadius * collisionRadius;

        for (int x = minX; x <= maxX; x++) {
            double dx = particleX - (x + 0.5D);
            for (int y = minY; y <= maxY; y++) {
                double dy = particleY - (y + 0.5D);
                double xySquared = dx * dx + dy * dy;
                if (xySquared > radiusSquared) continue;
                for (int z = minZ; z <= maxZ; z++) {
                    double dz = particleZ - (z + 0.5D);
                    if (xySquared + dz * dz > radiusSquared || !isSolid(x, y, z)) continue;
                    float fx = particleX - (float) (x + 0.5D);
                    float fy = particleY - (float) (y + 0.5D);
                    float fz = particleZ - (float) (z + 0.5D);
                    float distance = (float) Math.sqrt(Math.max(0.01F, fx * fx + fy * fy + fz * fz));
                    float strength = repulsionStrength * (1.0F - distance / collisionRadius);
                    if (strength <= 0.0F) continue;
                    float invDistance = 1.0F / distance;
                    force[0] += fx * invDistance * strength;
                    force[1] += fy * invDistance * strength;
                    force[2] += fz * invDistance * strength;
                }
            }
        }
        return force;
    }

    public boolean hasCollision(float x, float y, float z) {
        if (world == null) return false;
        int blockX = MathHelper.floor(x), blockY = MathHelper.floor(y), blockZ = MathHelper.floor(z);
        float margin = 0.08F;
        for (int bx = blockX - 1; bx <= blockX + 1; bx++) {
            if (x < bx - margin || x > bx + 1.0F + margin) continue;
            for (int by = blockY - 1; by <= blockY + 1; by++) {
                if (y < by - margin || y > by + 1.0F + margin) continue;
                for (int bz = blockZ - 1; bz <= blockZ + 1; bz++) {
                    if (z >= bz - margin && z <= bz + 1.0F + margin && isSolid(bx, by, bz)) return true;
                }
            }
        }
        return false;
    }

    private boolean isSolid(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        byte cached = collisionCache.get(key);
        if (cached != 0) return cached == SOLID;

        double dx = x + 0.5D - centerX, dy = y + 0.5D - centerY, dz = z + 0.5D - centerZ;
        if (dx * dx + dy * dy + dz * dz > radius * radius || world.isOutOfHeightLimit(y)) return false;
        position.set(x, y, z);
        BlockState state = world.getBlockState(position);
        boolean solid = !state.isAir() && !state.getCollisionShape(world, position).isEmpty();
        collisionCache.put(key, solid ? SOLID : EMPTY);
        return solid;
    }

    public void clear() {
        world = null;
        ticksSinceUpdate = 0;
        collisionCache.clear();
    }
}
