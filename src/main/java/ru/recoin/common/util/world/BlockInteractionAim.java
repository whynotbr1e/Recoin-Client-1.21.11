package ru.recoin.common.util.world;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public final class BlockInteractionAim {
    private BlockInteractionAim() {}

    public static Vec3d faceCenter(Box bounds, BlockPos block, Direction side) {
        double x = (bounds.minX + bounds.maxX) * 0.5D;
        double y = (bounds.minY + bounds.maxY) * 0.5D;
        double z = (bounds.minZ + bounds.maxZ) * 0.5D;
        switch (side) {
            case DOWN -> y = bounds.minY;
            case UP -> y = bounds.maxY;
            case NORTH -> z = bounds.minZ;
            case SOUTH -> z = bounds.maxZ;
            case WEST -> x = bounds.minX;
            case EAST -> x = bounds.maxX;
        }
        return new Vec3d(block.getX() + x, block.getY() + y, block.getZ() + z);
    }
}
