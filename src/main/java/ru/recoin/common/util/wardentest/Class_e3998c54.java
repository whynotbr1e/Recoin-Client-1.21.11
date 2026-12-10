package ru.recoin.common.util.wardentest;

import net.minecraft.util.math.Vec3d;

public final class Class_e3998c54 {
   public static Vec3d 方峚(Vec3d var0, Vec3d var1) {
      if (Math.hypot(var1.x - var0.x, var1.z - var0.z) != 0.0) {
         return var0.y != -25.0 ? new Vec3d(var0.x, -25.0, var0.z) : new Vec3d(var1.x, var0.y, var1.z);
      } else {
         return var1;
      }
   }

   public static Vec3d 方峛(Vec3d var0, Vec3d var1, double var2) {

      Vec3d var4 = var1.subtract(var0);
      double var5 = var4.length();
      double var7 = !(var5 <= var2) ? var2 / var5 : 1.0;
      return Vec3d.ZERO.lerp(var4, var7);
   }

   public static double 方峙(Vec3d var0, Vec3d var1) {

      double var2 = Math.hypot(var1.x - var0.x, var1.z - var0.z);
      return var2 != 0.0 ? Math.abs(var0.y + 25.0) + var2 + Math.abs(var1.y + 25.0) : Math.abs(var1.y - var0.y);
   }
}
