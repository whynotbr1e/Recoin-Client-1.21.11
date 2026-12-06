package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;

public final class Class_29e291c2 {
   public static List<Class_20422c86> 方循(
      Box var0, List<Vec3d> var1, Vec3d var2, double var3, Class_4e44cff2 var5, Class_d5a67a31 var6, float var7, float var8, int var9
   ) {
      Box var10 = var0.contract(!(var0.getLengthX() > 0.0) ? 0.0 : 0.01, !(var0.getLengthY() > 0.0) ? 0.0 : 0.01, !(var0.getLengthZ() > 0.0) ? 0.0 : 0.01);
      List<Vec3d> var11 = 方微(var10, var2);
      ArrayList var12 = new ArrayList();

      for (Vec3d var14 : var1) {
         Vec3d var15 = 方徫(var10, var14);
         方徭(var12, var14, var15, var0, var3, var5, var6, var7, var8, var9);

         for (Vec3d var17 : var11) {
            方徭(var12, var14, var17, var0, var3, var5, var6, var7, var8, var9);
         }
      }

      return var12;
   }

   public static Vec3d 方徫(Box var0, Vec3d var1) {
      return new Vec3d(MathHelper.clamp(var1.x, var0.minX, var0.maxX), MathHelper.clamp(var1.y, var0.minY, var0.maxY), MathHelper.clamp(var1.z, var0.minZ, var0.maxZ));
   }

   public static List<Vec3d> 方微(Box var0, Vec3d var1) {
      Vec3d var2 = new Vec3d(var0.getLengthX(), var0.getLengthY(), var0.getLengthZ()).multiply(var1.multiply(0.9999999999));
      ArrayList var3 = new ArrayList();

      for (double var4 = var0.minX; var4 < var0.maxX; var4 += var2.x) {
         for (double var6 = var0.minY; var6 < var0.maxY; var6 += var2.y) {
            var3.add(new Vec3d(var4, var6, var0.minZ));
            var3.add(new Vec3d(var4, var6, var0.maxZ));
         }
      }

      for (double var8 = var0.minX; var8 < var0.maxX; var8 += var2.x) {
         for (double var10 = var0.minZ; var10 < var0.maxZ; var10 += var2.z) {
            var3.add(new Vec3d(var8, var0.minY, var10));
            var3.add(new Vec3d(var8, var0.maxY, var10));
         }
      }

      for (double var9 = var0.minY; var9 < var0.maxY; var9 += var2.y) {
         for (double var11 = var0.minZ; var11 < var0.maxZ; var11 += var2.z) {
            var3.add(new Vec3d(var0.minX, var9, var11));
            var3.add(new Vec3d(var0.maxX, var9, var11));
         }
      }

      return var3;
   }

   public static boolean 方徬(World var0, Vec3d var1, Vec3d var2, Box var3) {
      Box var4 = var3.expand(1.0E-10);
      return Class_ca1f00c4.方徰(var1, var2, var4x -> {
         BlockHitResult var5 = var0.getBlockState(var4x).getOutlineShape(var0, var4x).raycast(var1, var2, var4x);
         return var5 == null || var4.contains(var5.getPos());
      });
   }

   public static void 方徭(
      List<Class_20422c86> var0, Vec3d var1, Vec3d var2, Box var3, double var4, Class_4e44cff2 var6, Class_d5a67a31 var7, float var8, float var9, int var10
   ) {
      Class_4e44cff2 var11 = Class_4e44cff2.between(var1, var2);
      if (!var3.contains(var1)) {
         Vec3d var12 = var1.add(var11.direction(0.0).multiply(var4));
         Optional var13 = var3.raycast(var1, var12);
         if (var13.isEmpty() || !var7.方徯(var1, (Vec3d)var13.get(), var3)) {
            return;
         }
      }

      float var14 = Math.abs(MathHelper.wrapDegrees(var6.yaw() - var11.yaw()));
      float var15 = Math.abs(MathHelper.wrapDegrees(var6.pitch() - var11.pitch()));
      if (var14 < var8 && var15 < var9) {
         var0.add(new Class_20422c86(var1, var2, var3, var10));
      }
   }
}
