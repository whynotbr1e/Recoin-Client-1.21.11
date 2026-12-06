package ru.recoin.common.util.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

public final class Class_b8cd39f2 {
   public static double 方徙(MinecraftClient var0) {
      return Math.min(3.0, var0.player.getBlockInteractionRange());
   }

   public static Vec3d 方徚(MinecraftClient var0, BlockPos var1, Vec3d var2, double var3) {
      VoxelShape var5 = var0.world.getBlockState(var1).getOutlineShape(var0.world, var1);
      if (var5.isEmpty()) {
         return var2;
      }

      double var6 = var0.player.getStandingEyeHeight();
      Vec3d var8 = var2.add(0.0, var6, 0.0);
      Vec3d var9 = Class_29e291c2.方徫(var5.getBoundingBox().offset(var1), var8);
      Vec3d var10 = var8.subtract(var9);
      double var11 = var10.length();
      double var13 = Math.max(0.5, var3 - 0.25);
      if (var11 <= var13) {
         return var2;
      }

      Vec3d var15 = var9.add(var10.multiply(var13 / var11)).add(0.0, -var6, 0.0);
      Box var16 = var0.player.getBoundingBox().offset(var2.subtract(var0.player.getEntityPos()));
      Vec3d var17 = var15.subtract(var2);
      double var18 = var17.length();
      if (var18 == 0.0) {
         return var2;
      }

      double var20 = Math.min(4.0, var18);
      int var22 = Math.max(1, (int)Math.ceil(var20 / 0.25));
      Vec3d var23 = var2;

      for (int var24 = 1; var24 <= var22; var24++) {
         Vec3d var25 = var17.multiply(var20 * var24 / (var22 * var18));
         if (!var0.world.isSpaceEmpty(var0.player, var16.offset(var25))) {
            break;
         }

         var23 = var2.add(var25);
      }

      return var23;
   }
}
