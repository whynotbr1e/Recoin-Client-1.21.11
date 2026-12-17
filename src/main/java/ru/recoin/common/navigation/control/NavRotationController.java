package ru.recoin.common.navigation.control;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.movement.Baritone;

public class NavRotationController {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private float targetYaw;
   private float targetPitch;
   private float currentYaw;
   private float currentPitch;
   private float velYaw;
   private float velPitch;
   private boolean active;
   private boolean initialized;
   private float appliedYaw;
   private float appliedPitch;
   private boolean clientLook;

   public void lookAt(Vec3d pos) {
      if (this.mc.player != null && pos != null) {
         Vec3d eyes = this.mc.player.getEyePos();
         double dx = pos.x - eyes.x;
         double dy = pos.y - eyes.y;
         double dz = pos.z - eyes.z;
         double dist2d = Math.hypot(dx, dz);
         float yaw = dist2d > 0.001 ? (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F : (this.initialized ? this.currentYaw : this.targetYaw);
         float pitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.max(dist2d, 0.001))));
         this.setTarget(yaw, pitch);
      }
   }

   public void lookAt(BlockPos pos) {
      if (pos != null) {
         this.lookAt(new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
      }
   }

   public void setTarget(float yaw, float pitch) {
      this.targetYaw = MathHelper.wrapDegrees(yaw);
      this.targetPitch = MathHelper.clamp(pitch, -89.0F, 89.0F);
      this.active = true;
   }

   public void update(float maxTurnSpeed) {
      this.update(maxTurnSpeed, this.usesClientLook());
   }

   private boolean usesClientLook() {
      return Baritone.INSTANCE != null && !Baritone.INSTANCE.freeLook.isValue();
   }

   public void update(float maxTurnSpeed, boolean clientLook) {
      this.updateWithProfile(maxTurnSpeed, clientLook, 26.0F, 9.0F, 16.0F, 6.0F, 0.55F);
   }

   public void updateMining() {
      this.updateWithProfile(40.0F, this.usesClientLook(), 36.0F, 16.0F, 24.0F, 12.0F, 0.65F);
   }

   private void updateWithProfile(float maxTurnSpeed, boolean clientLook,
                                  float yawLimit, float yawAccel, float pitchLimit, float pitchAccel, float responsiveness) {
      this.clientLook = clientLook;
      if (this.active && this.mc.player != null) {
         if (clientLook && this.initialized
            && (Math.abs(MathHelper.wrapDegrees(this.mc.player.getYaw() - this.appliedYaw)) > 0.01F || Math.abs(this.mc.player.getPitch() - this.appliedPitch) > 0.01F)
            )
          {
            this.initialized = false;
         }

         if (!this.initialized) {
            Angle initial = clientLook
               ? new Angle(this.mc.player.getYaw(), this.mc.player.getPitch())
               : (RotationController.INSTANCE.hasActiveRotation()
                  ? RotationController.INSTANCE.getRotation()
                  : RotationController.INSTANCE.getServerAngle());
            this.currentYaw = initial.getYaw();
            this.currentPitch = initial.getPitch();
            this.velYaw = 0.0F;
            this.velPitch = 0.0F;
            this.initialized = true;
         }

         float remYaw = MathHelper.wrapDegrees(this.targetYaw - this.currentYaw);
         float remPitch = this.targetPitch - this.currentPitch;
         float totalDist = (float)Math.hypot(remYaw, remPitch);
         if (totalDist < 0.35F && Math.abs(this.velYaw) < 0.5F && Math.abs(this.velPitch) < 0.5F) {
            this.currentYaw += remYaw;
            this.currentPitch = this.targetPitch;
            this.velYaw = 0.0F;
            this.velPitch = 0.0F;
            this.apply();
         } else {
            float stepYaw = SmoothTurn.step(remYaw, this.velYaw, yawLimit, yawAccel, responsiveness);
            float stepPitch = SmoothTurn.step(remPitch, this.velPitch, pitchLimit, pitchAccel, responsiveness);
            if (maxTurnSpeed > 0.0F && maxTurnSpeed < 360.0F) {
               stepYaw = MathHelper.clamp(stepYaw, -maxTurnSpeed, maxTurnSpeed);
               stepPitch = MathHelper.clamp(stepPitch, -maxTurnSpeed, maxTurnSpeed);
            }

            stepYaw = GCDUtil.getFixedRotation(stepYaw);
            stepPitch = GCDUtil.getFixedRotation(stepPitch);
            this.velYaw = stepYaw;
            this.velPitch = stepPitch;
            this.currentYaw += stepYaw;
            this.currentPitch = MathHelper.clamp(this.currentPitch + stepPitch, -89.0F, 89.0F);
            this.apply();
         }
      }
   }

   private void apply() {
      if (!this.clientLook) {
         NavSilentRotation.update(this.currentYaw, this.currentPitch, 360.0F, false);
         return;
      }
      NavSilentRotation.stop();
      this.mc.player.setYaw(this.currentYaw);
      this.mc.player.setPitch(this.currentPitch);
      this.mc.player.headYaw = this.currentYaw;
      this.mc.player.bodyYaw = this.currentYaw;
      this.appliedYaw = this.mc.player.getYaw();
      this.appliedPitch = this.mc.player.getPitch();
   }

   public void update() {
      this.update(0.0F);
   }

   public void snapToTarget() {
      if (this.active && this.mc.player != null) {
         this.clientLook = this.usesClientLook();
         this.currentYaw = this.getCurrentYaw() + MathHelper.wrapDegrees(this.targetYaw - this.getCurrentYaw());
         this.currentPitch = this.targetPitch;
         this.velYaw = 0.0F;
         this.velPitch = 0.0F;
         this.initialized = true;
         this.apply();
      }
   }

   public void reset() {
      if (this.active) NavSilentRotation.releaseSmooth();
      this.active = false;
      this.initialized = false;
      this.velYaw = 0.0F;
      this.velPitch = 0.0F;
   }

   public boolean isActive() {
      return this.active;
   }

   public float getTargetYaw() {
      return this.targetYaw;
   }

   public float getTargetPitch() {
      return this.targetPitch;
   }

   public float getCurrentYaw() {
      return this.initialized ? this.currentYaw : (this.mc.player != null ? this.mc.player.getYaw() : this.targetYaw);
   }

   public float getCurrentPitch() {
      return this.initialized ? this.currentPitch : (this.mc.player != null ? this.mc.player.getPitch() : this.targetPitch);
   }
}
