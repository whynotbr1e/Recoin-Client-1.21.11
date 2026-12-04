package ru.recoin.common.util.crystal;

import java.util.Optional;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public final class CombatRaycast implements ru.recoin.common.QuickImports {

   public static Vec3d trace(float amount, float amount2) {
      float amount3 = -amount * ((float) (Math.PI / 180.0));
      float amount4 = -amount2 * ((float) (Math.PI / 180.0));
      float amount5 = (float)Math.cos(amount4);
      return new Vec3d(Math.sin(amount3) * amount5, Math.sin(amount4), Math.cos(amount3) * amount5);
   }

   private static double trace(Vec3d vector, Vec3d vector2, Vec3d vector3) {
      Vec3d vector4 = vector3.subtract(vector2);
      double distance = vector4.lengthSquared();
      if (distance == 0.0) {
         return vector.squaredDistanceTo(vector2);
      } else {
         double distance2 = Math.max(0.0, Math.min(1.0, vector.subtract(vector2).dotProduct(vector4) / distance));
         return vector.squaredDistanceTo(vector2.add(vector4.multiply(distance2)));
      }
   }

   public static boolean trace(Box box, float amount, float amount2, double distance, boolean flag) {
      if (mc.player != null && mc.world != null) {
         Vec3d eyePosition = mc.player.getEyePos();
         if (box.contains(eyePosition)) {
            return true;
         } else {
            Vec3d vector = eyePosition.add(trace(amount, amount2).multiply(distance));
            Optional value = box.raycast(eyePosition, vector);
            if (value.isEmpty()) {
               return false;
            } else if (!flag) {
               return true;
            } else {
               BlockHitResult hit = mc.world.raycast(new RaycastContext(eyePosition, (Vec3d)value.get(), ShapeType.OUTLINE, FluidHandling.NONE, mc.player));
               return hit.getType() != Type.BLOCK || eyePosition.squaredDistanceTo(hit.getPos()) >= eyePosition.squaredDistanceTo((Vec3d)value.get());
            }
         }
      } else {
         return false;
      }
   }

   public static boolean trace(Vec3d vector, float amount, float amount2, double distance, double distance2) {
      Vec3d eyePosition = mc.player.getEyePos();
      Vec3d vector2 = eyePosition.add(trace(amount, amount2).multiply(distance));
      return trace(vector, eyePosition, vector2) <= distance2 * distance2;
   }

   private CombatRaycast() {
   }

   public static boolean trace(Entity entity, float amount, float amount2, double distance, boolean flag) {
      return trace(entity.getBoundingBox(), amount, amount2, distance, flag);
   }
}
