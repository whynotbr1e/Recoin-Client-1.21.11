package ru.recoin.common.util.crystal;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector2f;

public class AimAngles implements ru.recoin.common.QuickImports {
   private float yaw;
   private float pitch;

   private float wrapDifference(float amount, float amount2) {
      return MathHelper.wrapDegrees(amount - amount2);
   }

   public AimAngles quantizeRelativeTo(AimAngles angle) {
      if (!this.equals(angle)) {
         AngleDelta delta = angle.differenceTo(this);
         double distance = AimQuantizer.getSensitivityScale();
         int count = (int)(delta.getYaw() / distance);
         int count2 = (int)(delta.getPitch() / distance);
         return new AimAngles((float)(angle.getYaw() + count * distance), (float)(angle.getPitch() + count2 * distance));
      } else {
         return this;
      }
   }

   public static Vec3d vectorFromPitchYaw(float amount, float amount2) {
      float amount3 = -amount2 * ((float) (Math.PI / 180.0)) - ((float) Math.PI);
      float amount4 = -amount * ((float) (Math.PI / 180.0));
      float amount5 = (float)Math.cos(amount3);
      float amount6 = (float)Math.sin(amount3);
      float amount7 = (float)(-Math.cos(amount4));
      float amount8 = (float)Math.sin(amount4);
      return new Vec3d(amount6 * amount7, amount8, amount5 * amount7);
   }

   public float getPitch() {
      return this.pitch;
   }

   public void setYaw(float amount) {
      this.yaw = amount;
   }

   public AimAngles(Entity entity) {
      this.yaw = entity.getYaw();
      this.pitch = entity.getPitch();
   }

   protected boolean canEqual(Object owner) {
      return owner instanceof AimAngles;
   }

   public final Vec3d toVector() {
      float amount = this.pitch * ((float) (Math.PI / 180.0));
      float amount2 = -this.yaw * ((float) (Math.PI / 180.0));
      float amount3 = MathHelper.cos(amount2);
      float amount4 = MathHelper.sin(amount2);
      float amount5 = MathHelper.cos(amount);
      float amount6 = MathHelper.sin(amount);
      return new Vec3d(amount4 * amount5, -amount6, amount3 * amount5);
   }

   public AngleDelta differenceTo(AimAngles angle) {
      return new AngleDelta(this.wrapDifference(angle.yaw, this.yaw), this.wrapDifference(angle.pitch, this.pitch));
   }

   public AimAngles() {
   }

   @Override
   public String toString() {
      return "Rotation(yaw=" + this.getYaw() + ", pitch=" + this.getPitch() + ")";
   }

   @Override
   public int hashCode() {
      byte value = 59;
      int count = 1;
      count = count * 59 + Float.floatToIntBits(this.getYaw());
      return count * 59 + Float.floatToIntBits(this.getPitch());
   }

   public static float getCameraPitch() {
      return (mc.gameRenderer.getCamera().isThirdPerson() ? -1 : 1) * mc.gameRenderer.getCamera().getPitch();
   }

   public static AimAngles lastSent() {
      return new AimAngles(((ru.recoin.mixins.ClientPlayerEntityRotationAccessor)mc.player).recoin$getLastYaw(), ((ru.recoin.mixins.ClientPlayerEntityRotationAccessor)mc.player).recoin$getLastPitch());
   }

   public static Vector2f getCameraAngles() {
      return new Vector2f(getCameraYaw(), getCameraPitch());
   }

   public static float clampPitch(float amount) {
      return MathHelper.clamp(amount, (-90.0F), 90.0F);
   }

   public float getYaw() {
      return this.yaw;
   }

   public static AimAngles subtract(AimAngles angle, AimAngles angle2) {
      float yaw = MathHelper.wrapDegrees(angle2.getYaw() - angle.getYaw());
      float yaw2 = MathHelper.wrapDegrees(angle2.getPitch() - angle.getPitch());
      return new AimAngles(yaw, yaw2);
   }

   @Override
   public boolean equals(Object owner) {
      if (owner == this) {
         return true;
      } else if (!(owner instanceof AimAngles angle)) {
         return false;
      } else if (!angle.canEqual(this)) {
         return false;
      } else {
         return Float.compare(this.getYaw(), angle.getYaw()) != 0 ? false : Float.compare(this.getPitch(), angle.getPitch()) == 0;
      }
   }

   public AimAngles(float amount, float amount2) {
      this.yaw = amount;
      this.pitch = amount2;
   }

   public float distanceTo(AimAngles angle) {
      float yaw2 = MathHelper.wrapDegrees(angle.getYaw() - this.yaw);
      float pitch2 = angle.getPitch() - this.pitch;
      return (float)Math.hypot(Math.abs(yaw2), Math.abs(pitch2));
   }

   public void setPitch(float amount) {
      this.pitch = amount;
   }

   public static float getCameraYaw() {
      return MathHelper.wrapDegrees(mc.gameRenderer.getCamera().getYaw() + (mc.gameRenderer.getCamera().isThirdPerson() ? 180 : 0));
   }
}
