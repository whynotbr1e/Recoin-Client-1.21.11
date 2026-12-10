package ru.recoin.common.util.wardentest;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

public final class Class_ebf41e8d {
   public static final int 字慱 = 10;
   public static final double 字慲 = 24.0;
   public Class_e162cc5c 字慳 = new Class_e162cc5c();
   public Class_214346eb 字慴 = new Class_214346eb();
   public Vec3d 字慵;
   public Vec3d 字慶;
   public Vec3d 字慷;
   public double 字慸;
   public int 字慹;

   public void 方峩() {

      this.字慳.方巩();
      this.字慵 = null;
      this.方峨();
   }

   public void 方峨() {

      this.字慷 = null;
      this.字慹 = 0;
   }

   public boolean 方峦() {

         return this.字慵 != null && this.字慴.方怄(8000L);

   }

   public void resetPathTimeout() {

      this.字慴.方怈();
   }

   public double 方峪(double var1) {

         return var1;

   }

   public Vec3d 方峫(ClientPlayerEntity var1, Vec3d var2, Vec3d var3, boolean var4, boolean var5) {

      Vec3d var6 = var1.getEntityPos();
      if (this.字慵 != null && (this.字慵.squaredDistanceTo(var3) > 16.0 || var6.squaredDistanceTo(this.字慶) < 0.01)) {
         this.字慳.方巩();
         this.字慵 = null;
         this.方峨();
      }

      if (this.字慵 == null) {
         if (var5 && var6.squaredDistanceTo(var2) < 1.0) {
            this.方峨();
            return var2;
         }

         boolean var7 = var6.squaredDistanceTo(var2) > 0.0025;
         this.字慹 = var7 && this.字慷 != null && var6.squaredDistanceTo(this.字慷) < 4.0E-4 ? this.字慹 + 1 : 0;
         this.字慷 = var6;
         if (!var7) {
            return var2;
         }

         if (this.字慹 < 10 && Class_e162cc5c.方巟(var1, var6, 方峧(var6, var2))) {
            return var2;
         }

         this.字慳.方巩();
         this.字慵 = var3;
         this.字慶 = var2.y - var6.y > 2.0 && Math.hypot(var2.x - var6.x, var2.z - var6.z) < 1.0E-6 ? var2 : var3;
         this.字慸 = Double.POSITIVE_INFINITY;
         this.字慴.方怈();
         this.字慹 = 0;
      }

      double var9 = var6.distanceTo(this.字慶);
      if (var9 < this.字慸 - 0.5) {
         this.字慸 = var9;
         this.字慴.方怈();
      }

      return this.字慳.方州(var1, this.字慶);
   }

   public static Vec3d 方峧(Vec3d var0, Vec3d var1) {

      Vec3d var2 = var1.subtract(var0);
      double var3 = var2.length();
      return !(var3 > 24.0) ? var1 : var0.add(var2.multiply(24.0 / var3));
   }
}
