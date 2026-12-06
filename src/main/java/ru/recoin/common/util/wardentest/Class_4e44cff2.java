package ru.recoin.common.util.wardentest;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public record Class_4e44cff2(float pitch, float yaw) {

   public static Class_4e44cff2 between(Vec3d var0, Vec3d var1) {
      Vec3d var2 = var1.subtract(var0);
      double var3 = MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(var2.z, var2.x)) - 90.0);
      double var5 = MathHelper.wrapDegrees(Math.toDegrees(-Math.atan2(var2.y, Math.hypot(var2.x, var2.z))));
      return new Class_4e44cff2((float)var5, (float)var3);
   }

   public Vec3d direction(double var1) {
      double var3 = Math.cos(Math.toRadians(this.pitch));
      double var5 = Math.toRadians(-this.yaw);
      double var7 = -Math.sin(Math.toRadians(this.pitch + var1));
      return new Vec3d(Math.sin(var5) * var3, var7, Math.cos(var5) * var3);
   }

   public Class_4e44cff2 quantized(Class_4e44cff2 var1, double var2) {
      double var4 = Math.pow(var2 * 0.6 + 0.2, 3.0) * 1.2;
      float var6 = nxcbb44da(this.yaw, var1.yaw, var4);
      float var7 = MathHelper.clamp(nxcbb44da(this.pitch, var1.pitch, var4), -90.0F, 90.0F);
      return new Class_4e44cff2(var7, var6);
   }

   public static float nxcbb44da(float var0, float var1, double var2) {
      float var4 = var0 - var1;
      return var1 + (float)Math.round(var4 / var2) * (float)var2;
   }

   public float yaw() {
      return this.yaw;
   }
}
