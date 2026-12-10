package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.world.World;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

public final class Class_e162cc5c {
   public static final int 字扆 = 14000;
   public static final double 字扇 = 0.35;
   public static int[][] 字扈 = 方巣();
   public List<Vec3d> 字扉;
   public int 字扊;
   public Vec3d 字手;
   public Vec3d 字扌;
   public int 字才;
   public int 字扎;
   public int 字扏;
   public Vec3d 字扐;

   public void 方巩() {

      this.字扉 = null;
      this.字扊 = 0;
      this.字手 = null;
      this.字扌 = null;
      this.字才 = this.字扎 = this.字扏 = 0;
      this.字扐 = null;
   }

   public Vec3d 方州(ClientPlayerEntity var1, Vec3d var2) {

      World var3 = var1.getEntityWorld();
      Vec3d var4 = var1.getEntityPos();
      this.方左(var4);
      if (this.字扎 > 0) {
         this.字扎--;
      }

      if (this.字扏 <= 0) {
         if (this.字才 >= 12) {
            this.字扐 = 方巡(var1, var4);
            this.字才 = 0;
            this.字扉 = null;
            if (this.字扐 != null) {
               this.字扏 = 30;
               return this.字扐;
            }
         }
      } else {
         this.字扏--;
         if (this.字扐 != null && var4.squaredDistanceTo(this.字扐) > 0.36 && 方巟(var1, var4, this.字扐)) {
            return this.字扐;
         }

         this.字扏 = 0;
         this.字扉 = null;
      }

      Vec3d var5 = var2.subtract(var4);
      double var6 = var5.length();
      Vec3d var8 = !(var6 > 24.0) ? var2 : var4.add(var5.multiply(24.0 / var6));
      if (方巟(var1, var4, var8) && this.字才 < 12) {
         this.字扉 = null;
         return var2;
      }

      boolean var9 = this.字手 == null || this.字手.squaredDistanceTo(var2) > 4.0;
      boolean var10 = this.字扉 != null && this.字扊 < this.字扉.size() && !方巟(var1, var4, this.字扉.get(this.字扊));
      if ((this.字扉 == null || var9 || var10 || this.字扊 >= this.字扉.size()) && this.字扎 == 0) {
         this.字扉 = this.方巢(var1, var3, var4, var2);
         this.字扊 = 0;
         this.字手 = var2;
         this.字才 = 0;
         this.字扎 = 5;
      }

      if (this.字扉 != null && !this.字扉.isEmpty()) {
         while (this.字扊 < this.字扉.size() - 1 && var4.squaredDistanceTo(this.字扉.get(this.字扊)) < 0.81) {
            this.字扊++;
         }

         int var11 = this.字扊;

         for (int var12 = this.字扉.size() - 1; var12 > this.字扊; var12--) {
            if (!(var4.squaredDistanceTo(this.字扉.get(var12)) > 400.0) && 方巟(var1, var4, this.字扉.get(var12))) {
               var11 = var12;
               break;
            }
         }

         this.字扊 = var11;
         if (this.字扊 == this.字扉.size() - 1 && var4.squaredDistanceTo(this.字扉.get(this.字扊)) < 0.81) {
            this.字扉 = null;
         }

         return this.字扉 != null ? this.字扉.get(this.字扊) : var2;
      } else {
         return var2;
      }
   }

   public static Vec3d 方巡(ClientPlayerEntity var0, Vec3d var1) {

      for (int var2 = 6; var2 >= 2; var2--) {
         Vec3d var3 = var1.add(0.0, var2, 0.0);
         if (方巟(var0, var1, var3)) {
            return var3;
         }
      }

      return null;
   }

   public void 方左(Vec3d var1) {

      if (this.字扌 != null && var1.squaredDistanceTo(this.字扌) < 4.0E-4) {
         this.字才++;
      } else {
         this.字才 = Math.max(0, this.字才 - 2);
      }

      this.字扌 = var1;
   }

   public static boolean 方巟(ClientPlayerEntity var0, Vec3d var1, Vec3d var2) {

      Vec3d var3 = var2.subtract(var1);
      double var4 = var3.length();
      Box var6 = var0.getBoundingBox().offset(var1.subtract(var0.getEntityPos())).contract(0.02);
      int var7 = Math.max(1, (int)Math.ceil(var4 / 0.35));

      for (int var8 = 1; var8 <= var7; var8++) {
         Vec3d var9 = var3.multiply((double)var8 / var7);
         if (!var0.getEntityWorld().isSpaceEmpty(var0, var6.offset(var9))) {
            return false;
         }
      }

      return true;
   }

   public List<Vec3d> 方巢(ClientPlayerEntity var1, World var2, Vec3d var3, Vec3d var4) {

      BlockPos var5 = BlockPos.ofFloored(var3.x, var3.y + 0.1, var3.z);
      if (!方巤(var2, var5.getX(), var5.getY(), var5.getZ())) {
         if (!方巤(var2, var5.getX(), var5.getY() + 1, var5.getZ())) {
            return null;
         }

         var5 = var5.up();
      }

      BlockPos var6 = BlockPos.ofFloored(var4);
      PriorityQueue var7 = new PriorityQueue(__nx_lf$0());
      HashMap<Long, Double> var8 = new HashMap<>();
      Class_e162cc5cSupport_397a3c74 var9 = new Class_e162cc5cSupport_397a3c74(var5.asLong(), var5.getX(), var5.getY(), var5.getZ(), 0.0, 方巧(var5.getX(), var5.getY(), var5.getZ(), var6), null);
      var7.add(var9);
      var8.put(var9.key(), 0.0);
      Class_e162cc5cSupport_397a3c74 var10 = var9;
      double var11 = var9.f();
      int var13 = 0;

      while (!var7.isEmpty() && var13++ < 14000) {
         Class_e162cc5cSupport_397a3c74 var14 = (Class_e162cc5cSupport_397a3c74)var7.poll();
         if (!(var14.g() > var8.getOrDefault(var14.key(), Double.MAX_VALUE))) {
            double var15 = 方巧(var14.x(), var14.y(), var14.z(), var6);
            if (var15 < var11) {
               var11 = var15;
               var10 = var14;
            }

            if (var15 <= 1.5) {
               var10 = var14;
               break;
            }

            for (int[] var20 : 字扈) {
               int var21 = var14.x() + var20[0];
               int var22 = var14.y() + var20[1];
               int var23 = var14.z() + var20[2];
               if (var2.isChunkLoaded(new BlockPos(var21, var22, var23))
                  && var22 >= var2.getBottomY() + 1
                  && var22 <= var2.getTopYInclusive() - 2
                  && 方巤(var2, var21, var22, var23)
                  && (var20[0] == 0 || var20[2] == 0 || 方巤(var2, var14.x() + var20[0], var14.y(), var14.z()) && 方巤(var2, var14.x(), var14.y(), var14.z() + var20[2]))
                  && (var20[1] == 0 || var20[0] == 0 && var20[2] == 0 || 方巤(var2, var14.x(), var22, var14.z()) && 方巤(var2, var21, var14.y(), var23))) {
                  double var24 = Math.sqrt(var20[0] * var20[0] + var20[1] * var20[1] + var20[2] * var20[2]);
                  double var26 = var14.g() + var24 + (!方巨(var2, var21, var22, var23) ? 0.0 : 0.6);
                  long var28 = BlockPos.asLong(var21, var22, var23);
                  if (!(var26 >= var8.getOrDefault(var28, Double.MAX_VALUE))) {
                     var8.put(var28, var26);
                     var7.add(new Class_e162cc5cSupport_397a3c74(var28, var21, var22, var23, var26, var26 + 方巧(var21, var22, var23, var6) * 1.3, var14));
                  }
               }
            }
         }
      }

      if (var10 == var9) {
         return null;
      }

      ArrayList var30 = new ArrayList();

      for (Class_e162cc5cSupport_397a3c74 var31 = var10; var31 != null; var31 = var31.parent()) {
         var30.add(new Vec3d(var31.x() + 0.5, var31.y() + 0.05, var31.z() + 0.5));
      }

      Collections.reverse(var30);
      if (var11 <= 1.5) {
         var30.add(var4);
      }

      return var30;
   }

   public static double 方巧(int var0, int var1, int var2, BlockPos var3) {

      double var4 = var0 - var3.getX();
      double var6 = var1 - var3.getY();
      double var8 = var2 - var3.getZ();
      return Math.sqrt(var4 * var4 + var6 * var6 + var8 * var8);
   }

   public static boolean 方巤(World var0, int var1, int var2, int var3) {

         return 方巠(var0, var1, var2, var3) && 方巠(var0, var1, var2 + 1, var3) && !方工(var0, var1, var2 - 1, var3);

   }

   public static boolean 方工(World var0, int var1, int var2, int var3) {

      BlockPos var4 = new BlockPos(var1, var2, var3);
      VoxelShape var5 = var0.getBlockState(var4).getCollisionShape(var0, var4);
      return !var5.isEmpty() && var5.getMax(Axis.Y) > 1.0;
   }

   public static boolean 方巠(World var0, int var1, int var2, int var3) {

      BlockPos var4 = new BlockPos(var1, var2, var3);
      BlockState var5 = var0.getBlockState(var4);
      return var5.getCollisionShape(var0, var4).isEmpty() && !var5.getFluidState().isIn(FluidTags.LAVA);
   }

   public static boolean 方巨(World var0, int var1, int var2, int var3) {

         return !方巠(var0, var1 + 1, var2, var3)
            || !方巠(var0, var1 - 1, var2, var3)
            || !方巠(var0, var1, var2, var3 + 1)
            || !方巠(var0, var1, var2, var3 - 1)
            || !方巠(var0, var1, var2 + 2, var3)
            || !方巠(var0, var1, var2 - 1, var3);

   }

   public static int[][] 方巣() {

      ArrayList<int[]> var0 = new ArrayList<>();

      for (int var1 = -1; var1 <= 1; var1++) {
         for (int var2 = -1; var2 <= 1; var2++) {
            for (int var3 = -1; var3 <= 1; var3++) {
               if (var1 != 0 || var2 != 0 || var3 != 0) {
                  var0.add(new int[]{var1, var2, var3});
               }
            }
         }
      }

      return var0.toArray(new int[0][]);
   }

   // $VF: synthetic method
   public static Comparator __nx_lf$0() {
      return (var0, var1) -> Double.compare(((ru.recoin.common.util.wardentest.Class_e162cc5cSupport_397a3c74)var0).f(), ((ru.recoin.common.util.wardentest.Class_e162cc5cSupport_397a3c74)var1).f());
   }
}
