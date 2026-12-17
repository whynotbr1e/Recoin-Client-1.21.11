package ru.recoin.common.navigation.control;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;
import ru.recoin.implement.features.modules.movement.Baritone;

public final class NavSilentRotation {
   private static final float RESET_YAW_SPEED = 38.0F;
   private static final float RESET_PITCH_SPEED = 24.0F;

   private static final RotationConfig ROTATION = new RotationConfig(new AngleSmoothMode("Navigation") {
      @Override
      public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
         if (target == null) return current;
         if (current == null) current = AngleUtil.cameraAngle();
         if (point != null) {
            return target;
         }
         // Smooth head return to camera when Baritone releases rotation.
         Angle delta = AngleUtil.calculateDelta(current, target);
         float yaw = current.getYaw() + MathHelper.clamp(delta.getYaw(), -RESET_YAW_SPEED, RESET_YAW_SPEED);
         float pitch = current.getPitch() + MathHelper.clamp(delta.getPitch(), -RESET_PITCH_SPEED, RESET_PITCH_SPEED);
         return new Angle(yaw, MathHelper.clamp(pitch, -89.0F, 89.0F));
      }

      @Override
      public Vec3d randomValue() {
         return Vec3d.ZERO;
      }
   }, true, true);

   private NavSilentRotation() {
   }

   public static void update(float yaw, float pitch, float speed, boolean clientLook) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null) {
         return;
      }

      pitch = MathHelper.clamp(pitch, -89.0F, 89.0F);
      if (clientLook || Baritone.INSTANCE == null) {
         float stepYaw = MathHelper.clamp(MathHelper.wrapDegrees(yaw - mc.player.getYaw()), -speed, speed);
         float stepPitch = MathHelper.clamp(pitch - mc.player.getPitch(), -speed, speed);
         mc.player.setYaw(mc.player.getYaw() + GCDUtil.getFixedRotation(stepYaw));
         mc.player.setPitch(MathHelper.clamp(mc.player.getPitch() + GCDUtil.getFixedRotation(stepPitch), -90.0F, 90.0F));
      } else {
         if (!RotationController.INSTANCE.hasActiveRotation()) {
            RotationController.INSTANCE.setRotation(RotationController.INSTANCE.getServerAngle());
         }
         Angle current = RotationController.INSTANCE.getRotation();
         float limit = speed > 0.0F ? speed : 360.0F;
         float nextYaw = current.getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(yaw - current.getYaw()), -limit, limit);
         float nextPitch = current.getPitch() + MathHelper.clamp(pitch - current.getPitch(), -limit, limit);
         Angle next = new Angle(nextYaw, nextPitch);
         RotationController.INSTANCE.rotateTo(ROTATION.createRotationPlan(next, next.toVector(), null, 1),
            2, TaskPriority.HIGH_IMPORTANCE_1, Baritone.INSTANCE);
      }
   }

   public static void releaseSmooth() {
      if (Baritone.INSTANCE != null) {
         RotationController.INSTANCE.getRotationPlanTaskProcessor().removeProvider(Baritone.INSTANCE);
      }
   }

   public static void stop() {
      if (Baritone.INSTANCE != null) {
         RotationController.INSTANCE.release(Baritone.INSTANCE);
      }
   }
}
