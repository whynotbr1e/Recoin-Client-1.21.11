package ru.recoin.common.util.wardentest;

import java.util.function.Predicate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class Class_ca1f00c4 {
   public static boolean 方徰(Vec3d var0, Vec3d var1, Predicate<BlockPos> var2) {
      if (var0.equals(var1)) {
         return true;
      }

      double var3 = MathHelper.lerp(-1.0E-7, var1.x, var0.x);
      double var5 = MathHelper.lerp(-1.0E-7, var1.y, var0.y);
      double var7 = MathHelper.lerp(-1.0E-7, var1.z, var0.z);
      double var9 = MathHelper.lerp(-1.0E-7, var0.x, var1.x);
      double var11 = MathHelper.lerp(-1.0E-7, var0.y, var1.y);
      double var13 = MathHelper.lerp(-1.0E-7, var0.z, var1.z);
      int var15 = MathHelper.floor(var9);
      int var16 = MathHelper.floor(var11);
      int var17 = MathHelper.floor(var13);
      BlockPos.Mutable var18 = new BlockPos.Mutable(var15, var16, var17);
      if (!var2.test(var18)) {
         return false;
      }

      double var19 = var3 - var9;
      double var21 = var5 - var11;
      double var23 = var7 - var13;
      int var25 = MathHelper.sign(var19);
      int var26 = MathHelper.sign(var21);
      int var27 = MathHelper.sign(var23);
      double var28 = var25 != 0 ? var25 / var19 : Double.MAX_VALUE;
      double var30 = var26 != 0 ? var26 / var21 : Double.MAX_VALUE;
      double var32 = var27 != 0 ? var27 / var23 : Double.MAX_VALUE;
      double var34 = var28 * (var25 <= 0 ? MathHelper.fractionalPart(var9) : 1.0 - MathHelper.fractionalPart(var9));
      double var36 = var30 * (var26 <= 0 ? MathHelper.fractionalPart(var11) : 1.0 - MathHelper.fractionalPart(var11));
      double var38 = var32 * (var27 <= 0 ? MathHelper.fractionalPart(var13) : 1.0 - MathHelper.fractionalPart(var13));

      while (var34 <= 1.0 || var36 <= 1.0 || var38 <= 1.0) {
         if (var34 < var36 && var34 < var38) {
            var15 += var25;
            var34 += var28;
         } else if (var34 >= var36 && var36 < var38) {
            var16 += var26;
            var36 += var30;
         } else {
            var17 += var27;
            var38 += var32;
         }

         if (!var2.test(var18.set(var15, var16, var17))) {
            return false;
         }
      }

      return true;
   }
}
