package ru.recoin.common.util.combat;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;

@UtilityClass
public class CombatRaycast {
    private MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public HitResult raycast(Vec3d from, Vec3d to, RaycastContext.ShapeType shape, RaycastContext.FluidHandling fluid) {
        MinecraftClient mc = mc();
        if (mc.world == null || mc.player == null) return BlockHitResult.createMissed(Vec3d.ZERO, Direction.UP, BlockPos.ORIGIN);
        return mc.world.raycast(new RaycastContext(from, to, shape, fluid, mc.player));
    }

    public boolean canSee(Vec3d from, Vec3d to) {
        if (mc().world == null || from == null || to == null) return false;
        return raycast(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE).getType() != HitResult.Type.BLOCK;
    }

    public boolean canSee(Vec3d to) {
        MinecraftClient mc = mc();
        return mc.player != null && canSee(mc.player.getEyePos(), to);
    }

    public HitResult raycastBlocks(float yaw, float pitch, double distance, boolean fluids) {
        MinecraftClient mc = mc();
        if (mc.player == null || mc.world == null) return BlockHitResult.createMissed(Vec3d.ZERO, Direction.UP, BlockPos.ORIGIN);
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(RotationMath.rotationVector(pitch, yaw).multiply(distance));
        return mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE,
                fluids ? RaycastContext.FluidHandling.ANY : RaycastContext.FluidHandling.NONE, mc.player));
    }

    public BlockHitResult raycastBlock(BlockPos pos, float yaw, float pitch, float range) {
        MinecraftClient mc = mc();
        if (mc.player == null || mc.world == null || pos == null) return null;
        VoxelShape shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
        if (shape.isEmpty()) return null;
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(RotationMath.direction(yaw, pitch).multiply(range));
        BlockHitResult hit = shape.raycast(eye, end, pos);
        return hit != null && hit.getBlockPos().equals(pos) && eye.squaredDistanceTo(hit.getPos()) <= range * range ? hit : null;
    }

    public boolean isLookingAtEntity(Entity target, float yaw, float pitch, float range, boolean throughWalls) {
        MinecraftClient mc = mc();
        Entity camera = mc.getCameraEntity();
        if (camera == null || mc.world == null || target == null) return false;
        double maxSq = range * range;
        Vec3d eye = camera.getEyePos();
        Vec3d end = eye.add(RotationMath.direction(yaw, pitch).multiply(range));
        if (!throughWalls) {
            HitResult blockHit = raycast(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE);
            if (blockHit.getType() == HitResult.Type.BLOCK) maxSq = Math.min(maxSq, eye.squaredDistanceTo(blockHit.getPos()));
        }
        EntityHitResult hit = ProjectileUtil.raycast(camera, eye, end, target.getBoundingBox(),
                entity -> !entity.isSpectator() && entity.isAlive() && entity == target, maxSq);
        return hit != null;
    }

    public boolean rayIntersectsEntity(float yaw, float pitch, double distance, Entity entity) {
        MinecraftClient mc = mc();
        if (mc.player == null || entity == null) return false;
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(RotationMath.rotationVector(pitch, yaw).multiply(distance));
        Box box = entity.getBoundingBox();
        return box.contains(eye) || box.raycast(eye, end).isPresent();
    }

    public boolean isYawFacing(LivingEntity entity, float pitch) {
        MinecraftClient mc = mc();
        if (mc.player == null || entity == null) return false;
        Vec3d direction = centerOf(entity).subtract(mc.player.getEyePos()).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90.0F;
        return rayIntersectsEntity(yaw, pitch, 6.0D, entity);
    }

    public boolean isPitchFacing(LivingEntity entity, float yaw) {
        MinecraftClient mc = mc();
        if (mc.player == null || entity == null) return false;
        Vec3d direction = centerOf(entity).subtract(mc.player.getEyePos()).normalize();
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, Math.sqrt(direction.x * direction.x + direction.z * direction.z)));
        return rayIntersectsEntity(yaw, pitch, 6.0D, entity);
    }

    public double rayDistance(Entity entity, float yaw, float pitch) {
        MinecraftClient mc = mc();
        if (entity == null || mc.player == null) return Double.MAX_VALUE;
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(RotationMath.direction(yaw, pitch).multiply(100.0D));
        return entity.getBoundingBox().expand(entity.getTargetingMargin()).raycast(eye, end)
                .map(eye::distanceTo)
                .orElseGet(() -> clampToBox(eye, entity.getBoundingBox()).distanceTo(eye));
    }

    public Vec3d clampToBox(Vec3d point, Box box) {
        return new Vec3d(MathHelper.clamp(point.x, box.minX, box.maxX), MathHelper.clamp(point.y, box.minY, box.maxY), MathHelper.clamp(point.z, box.minZ, box.maxZ));
    }

    private Vec3d centerOf(LivingEntity entity) {
        return new Vec3d(entity.getX(), entity.getY(), entity.getZ()).add(0.0D, entity.getHeight() / 2.0F, 0.0D);
    }
}
