package ru.recoin.implement.features.modules.combat.killaura.rotation;

import lombok.experimental.UtilityClass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackPerpetrator;

import java.util.Objects;
import java.util.function.Predicate;

@UtilityClass
public class RaytracingUtil implements QuickImports {
    public BlockHitResult raycast(double range, Angle angle, boolean includeFluids) {
       return raycast(Objects.requireNonNull(mc.player).getCameraPosVec(1.0F),range,angle,includeFluids);
    }

    public BlockHitResult raycast(Vec3d vec, double range, Angle angle, boolean includeFluids) {
        Entity entity = mc.getCameraEntity();

        if (entity == null) {
            return null;
        }

        Vec3d rotationVec = angle.toVector();
        Vec3d end = vec.add(rotationVec.x * range, rotationVec.y * range, rotationVec.z * range);

        World world = mc.world;
        if (world == null) {
            return null;
        }

        RaycastContext.FluidHandling fluidHandling = includeFluids ? RaycastContext.FluidHandling.ANY : RaycastContext.FluidHandling.NONE;
        RaycastContext context = new RaycastContext(vec, end, RaycastContext.ShapeType.OUTLINE, fluidHandling, entity);

        return world.raycast(context);
    }

    public BlockHitResult raycast(Vec3d start, Vec3d end, RaycastContext.ShapeType shapeType) {
        return raycast(start, end, shapeType, mc.player);
    }

    public BlockHitResult raycast(Vec3d start, Vec3d end, RaycastContext.ShapeType shapeType, Entity entity) {
        return raycast(start, end, shapeType, RaycastContext.FluidHandling.NONE, entity);
    }

    public BlockHitResult raycast(Vec3d start, Vec3d end, RaycastContext.ShapeType shapeType, RaycastContext.FluidHandling fluidHandling, Entity entity) {
        return mc.world.raycast(new RaycastContext(start, end, shapeType, fluidHandling, entity));
    }

    public EntityHitResult raytraceEntity(double range, Angle angle, Predicate<Entity> filter) {
        Entity entity = mc.player;
        if (entity == null) return null;

        Vec3d cameraVec = entity.getCameraPosVec(1.0F);
        Vec3d rotationVec = angle.toVector();

        Vec3d vec3d3 = cameraVec.add(rotationVec.x * range, rotationVec.y * range, rotationVec.z * range);
        Box box = entity.getBoundingBox().stretch(rotationVec.multiply(range)).expand(1.0, 1.0, 1.0);

        return ProjectileUtil.raycast(entity, cameraVec, vec3d3, box, (e) -> !e.isSpectator() && filter.test(e), range * range);
    }

    public HitResult raycastCrosshair(Entity entity, double blockRange, double entityRange,
                                      float tickDelta, Angle angle) {
        if (entity == null || mc.world == null) return null;

        double range = Math.max(blockRange, entityRange);
        Vec3d start = entity.getCameraPosVec(tickDelta);
        Vec3d direction = angle.toVector();
        Vec3d end = start.add(direction.multiply(range));
        BlockHitResult blockHit = mc.world.raycast(new RaycastContext(
                start, end, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, entity
        ));

        double blockDistanceSq = blockHit.getType() == HitResult.Type.MISS
                ? range * range
                : start.squaredDistanceTo(blockHit.getPos());
        Box searchBox = entity.getBoundingBox().stretch(direction.multiply(range)).expand(1.0D);
        EntityHitResult entityHit = ProjectileUtil.raycast(
                entity, start, end, searchBox,
                EntityPredicates.CAN_HIT,
                Math.min(blockDistanceSq, entityRange * entityRange)
        );
        if (entityHit != null && start.squaredDistanceTo(entityHit.getPos()) < blockDistanceSq) {
            return entityHit;
        }
        if (blockHit.getType() != HitResult.Type.MISS && blockDistanceSq <= blockRange * blockRange) {
            return blockHit;
        }

        Vec3d missPos = start.add(direction.multiply(blockRange));
        return BlockHitResult.createMissed(
                missPos,
                Direction.getFacing(direction).getOpposite(),
                BlockPos.ofFloored(missPos)
        );
    }

    public boolean rayTrace(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        Angle angle = RotationController.INSTANCE.getRotation();
        return rayTrace(angle.toVector(), config.getMaximumRange(), config.getBox(), config.isPartialBlocksOnly());
    }

    public boolean rayTrace(double range, Box box) {
        return rayTrace(RotationController.INSTANCE.getRotation().toVector(), range, box);
    }

    public boolean rayTrace(double range, Box box, boolean onlyThroughPartialBlocks) {
        return rayTrace(RotationController.INSTANCE.getRotation().toVector(), range, box, onlyThroughPartialBlocks);
    }

    public boolean rayTrace(Vec3d clientVec, double range, Box box) {
        Vec3d cameraVec = Objects.requireNonNull(mc.player).getEyePos();
        return box.contains(cameraVec) || box.raycast(cameraVec,cameraVec.add(clientVec.multiply(range))).isPresent();
    }

    public boolean rayTrace(Vec3d clientVec, double range, Box box, boolean onlyThroughPartialBlocks) {
        Vec3d cameraVec = Objects.requireNonNull(mc.player).getEyePos();
        Vec3d end = cameraVec.add(clientVec.multiply(range));
        if (box.contains(cameraVec)) return true;
        Vec3d hitPoint = box.raycast(cameraVec, end).orElse(null);
        return hitPoint != null && (!onlyThroughPartialBlocks
                || canSeeThroughPartialBlocks(cameraVec, hitPoint));
    }

    public boolean canSeeThroughPartialBlocks(Vec3d start, Vec3d end) {
        Vec3d direction = end.subtract(start);
        double length = direction.length();
        if (length < 1.0E-6D || mc.world == null) return true;
        direction = direction.multiply(1.0D / length);
        Vec3d cursor = start;
        BlockPos previous = null;

        for (int i = 0; i < 16; i++) {
            BlockHitResult hit = mc.world.raycast(new RaycastContext(
                    cursor, end, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() == HitResult.Type.MISS) return true;
            BlockPos position = hit.getBlockPos();
            if (mc.world.getBlockState(position).isFullCube(mc.world, position)) return false;

            Vec3d next = hit.getPos().add(direction.multiply(0.01D));
            if (position.equals(previous)) next = cursor.add(direction.multiply(0.0625D));
            if (next.squaredDistanceTo(end) >= start.squaredDistanceTo(end)) return true;
            previous = position;
            cursor = next;
        }
        return false;
    }
}
