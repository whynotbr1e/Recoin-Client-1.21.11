package ru.recoin.common.util.crystal;

import java.util.Objects;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

public final class AimQuantizer implements ru.recoin.common.QuickImports {

   public static Vec3d closestPointToEntity(Vec3d vector, Entity entity) {
      return closestPoint(vector, entity.getBoundingBox());
   }

   private AimQuantizer() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   public static float mouseSteps(float amount) {
      return Math.round(amount / getStep());
   }

   public static boolean intersectsBox(Vec3d vector, double distance, Box box) {
      Vec3d eyePosition = Objects.requireNonNull(mc.player).getEyePos();
      return box.contains(eyePosition) || box.raycast(eyePosition, eyePosition.add(vector.multiply(distance))).isPresent();
   }

   public static Vec3d nearestTargetVector(Entity entity) {
      Vec3d eyePosition = mc.player.getCameraPosVec(mc.getRenderTickCounter().getTickProgress(true));
      return closestPointToEntity(eyePosition, entity).subtract(eyePosition);
   }

   public static Vec3d closestPoint(Vec3d vector, Box box) {
      return new Vec3d(
         Math.clamp(vector.getX(), box.minX, box.maxX), Math.clamp(vector.getY(), box.minY, box.maxY), Math.clamp(vector.getZ(), box.minZ, box.maxZ)
      );
   }

   public static float quantize(float amount) {
      return Math.round(amount / getStep()) * getStep();
   }

   public static Vec2f angleToCoordinates(double distance, double distance2, double distance3) {
      double distance4 = distance - mc.player.getX();
      double distance5 = distance2 - mc.player.getEyeY();
      double distance6 = distance3 - mc.player.getZ();
      double distance7 = MathHelper.sqrt((float)(distance4 * distance4 + distance6 * distance6));
      float amount = (float)(MathHelper.atan2(distance6, distance4) * 180.0 / Math.PI - 90.0);
      float amount2 = (float)(-MathHelper.atan2(distance5, distance7) * 180.0 / Math.PI);
      return new Vec2f(amount, amount2);
   }

   public static float truncateToStep(float amount) {
      float amount2 = getStep();
      return amount2 <= 0.0F ? amount : amount - amount % amount2;
   }

   public static float getSensitivityScale() {
      double distance = (Double)mc.options.getMouseSensitivity().getValue();
      return (float)(Math.pow(distance * 0.6F + 0.2F, 3.0) * 8.0);
   }

   public static float roundToStep(float amount) {
      return mouseSteps(amount) * getStep();
   }

   public static boolean intersectsAngles(AimAngles angle, double distance, Box box) {
      Vec3d eyePosition = Objects.requireNonNull(mc.player).getEyePos();
      return box.contains(eyePosition) || box.raycast(eyePosition, eyePosition.add(angle.toVector().multiply(distance))).isPresent();
   }

   public static Vec2f angleToPosition(Vec3d vector) {
      return angleToCoordinates(vector.x, vector.y, vector.z);
   }

   public static float getStep() {
      double distance = 0.15;
      return (float)(getSensitivityScale() * distance);
   }
}
