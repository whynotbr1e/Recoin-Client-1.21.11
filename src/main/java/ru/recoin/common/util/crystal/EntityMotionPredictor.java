package ru.recoin.common.util.crystal;

import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class EntityMotionPredictor {

   public static EntityMotionPredictor.PredictedMotion predict(LivingEntity entity, int count) {
      Box box = entity.getBoundingBox();
      Vec3d vector = entity instanceof PlayerEntity ? new Vec3d(entity.getX() - entity.lastX, entity.getY() - entity.lastY, entity.getZ() - entity.lastZ) : entity.getVelocity();
      boolean flag = entity.isOnGround();

      for (int index = 0; index < count; index++) {
         Vec3d vector2 = Entity.adjustMovementForCollisions(entity, vector, box, entity.getEntityWorld(), List.of());
         box = box.offset(vector2);
         boolean flag2 = vector.x != vector2.x || vector.z != vector2.z;
         boolean flag3 = vector.y != vector2.y;
         flag = flag3 && vector.y < 0.0;
         double distance = vector.x != vector2.x ? 0.0 : vector2.x;
         double distance2 = vector.z != vector2.z ? 0.0 : vector2.z;
         double distance3 = flag ? 0.0 : vector2.y;
         boolean flag4 = intersectsFluid(entity, box, true);
         boolean flag5 = intersectsFluid(entity, box, false);
         if (entity.isGliding()) {
            vector = new Vec3d(distance * 0.99, distance3 * 0.98, distance2 * 0.99);
         } else if (flag4) {
            vector = new Vec3d(distance * 0.8, (distance3 - 0.08) * 0.8, distance2 * 0.8);
            if (flag2 && hasCollisionFreeMovement(entity, box, vector.x, 0.6, vector.z)) {
               vector = new Vec3d(vector.x, 0.3, vector.z);
            }
         } else if (flag5) {
            vector = new Vec3d(distance * 0.5, (distance3 - 0.02) * 0.5, distance2 * 0.5);
            if (flag2 && hasCollisionFreeMovement(entity, box, vector.x, 0.6, vector.z)) {
               vector = new Vec3d(vector.x, 0.3, vector.z);
            }
         } else {
            BlockPos position = BlockPos.ofFloored((box.minX + box.maxX) * 0.5, box.minY, (box.minZ + box.maxZ) * 0.5);
            if (entity.getEntityWorld().getBlockState(position).isIn(BlockTags.CLIMBABLE)) {
               distance = Math.max((-0.15), Math.min(0.15, distance));
               distance2 = Math.max((-0.15), Math.min(0.15, distance2));
               distance3 = Math.max(distance3, (-0.15));
               if (flag2) {
                  distance3 = 0.2;
               }
            }

            double distance4 = entity.hasStatusEffect(StatusEffects.SLOW_FALLING) && distance3 <= 0.0 ? 0.01 : 0.08;
            StatusEffectInstance effect = entity.getStatusEffect(StatusEffects.LEVITATION);
            if (effect != null) {
               distance3 += (0.05 * (effect.getAmplifier() + 1) - distance3) * 0.2;
            } else if (!entity.hasNoGravity()) {
               distance3 -= distance4;
            }

            BlockPos position2 = BlockPos.ofFloored((box.minX + box.maxX) * 0.5, box.minY - 0.5000001, (box.minZ + box.maxZ) * 0.5);
            BlockState state = entity.getEntityWorld().getBlockState(position2);
            float amount = flag ? state.getBlock().getSlipperiness() * 0.91F : 0.91F;
            vector = new Vec3d(distance * amount, distance3 * 0.98, distance2 * amount);
         }
      }

      return new EntityMotionPredictor.PredictedMotion(box, new Vec3d((box.minX + box.maxX) * 0.5, box.minY, (box.minZ + box.maxZ) * 0.5));
   }

   private EntityMotionPredictor() {
   }

   private static boolean hasCollisionFreeMovement(LivingEntity entity, Box box, double distance, double distance2, double distance3) {
      return Entity.adjustMovementForCollisions(entity, new Vec3d(distance, distance2, distance3), box, entity.getEntityWorld(), List.of()).equals(new Vec3d(distance, distance2, distance3));
   }

   private static boolean intersectsFluid(LivingEntity entity, Box box, boolean flag) {
      int count = (int)Math.floor(box.minX);
      int count2 = (int)Math.floor(box.minY);
      int count3 = (int)Math.floor(box.minZ);
      int count4 = (int)Math.floor(box.maxX - 1.0E-7);
      int count5 = (int)Math.floor(box.maxY - 1.0E-7);
      int count6 = (int)Math.floor(box.maxZ - 1.0E-7);

      for (int index = count; index <= count4; index++) {
         for (int index2 = count2; index2 <= count5; index2++) {
            for (int index3 = count3; index3 <= count6; index3++) {
               FluidState value = entity.getEntityWorld().getFluidState(new BlockPos(index, index2, index3));
               if (flag ? value.isIn(FluidTags.WATER) : value.isIn(FluidTags.LAVA)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public record PredictedMotion(Box box, Vec3d position) {
   }
}
