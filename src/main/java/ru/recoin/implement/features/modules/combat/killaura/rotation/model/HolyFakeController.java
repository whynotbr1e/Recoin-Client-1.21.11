package ru.recoin.implement.features.modules.combat.killaura.rotation.model;

import java.lang.reflect.Array;
import java.util.Random;

public final class HolyFakeController {
   public static final double CONST1 = 5.0;
   public static final int CONST2 = 30;
   public static final float CONST3 = 45.0F;
   public static final int CONST4 = 20;
   public static final int CONST5 = 8;
   public static final int CONST6 = 4;
   public static final int CONST7 = 2;
   public static final float CONST8 = 1.0F;
   public static float[] CONST9;
   public static float[] CONST10;
   public static float[] CONST11;
   public static final float CONST12 = 32.0F;
   public static final float CONST13 = 0.38F;
   public static final float CONST14 = 2.0F;
   public static final float CONST15 = 4.0F;
   public static final float CONST16 = 1.0F;
   public static final float CONST17 = 8.0F;
   public static final int CONST18 = 32;
   public static float[] CONST19;
   public HolyFakeNetwork field1;
   public HolyFakeState field2;
   public Random field3;
   public float[] field4;
   public float[] field5;
   public boolean flag1;
   public float floatVal1;
   public float floatVal2;
   public float floatVal3;
   public float floatVal4;
   public float floatVal5;
   public float floatVal6;
   public float floatVal7;
   public int intVal1;
   public int intVal2;
   public int intVal3;
   public boolean flag2;

   public HolyFakeController(HolyFakeNetwork var1, Random var2) {
      this.method_3212(var1, var2);
   }

   public void reset(float var1, float var2) {
      int var22;
      label16: {
         HolyFakeState var3 = this.field2;
         var3.clear();
         var22 = (byte)0;
         this.flag1 = (var22 != 0);
         this.floatVal3 = var1;
         this.floatVal4 = var2;
         double var15 = var1;
         double var7 = var2;
         double var16 = Math.hypot(var15, var7);
         float var17 = (float)var16;
         this.floatVal5 = var17;
         float var23 = 0.0F;
         this.floatVal7 = var23;
         this.floatVal6 = var23;
         var22 = (byte)30;
         this.intVal1 = var22;
         var22 = (byte)0;
         this.intVal2 = var22;
         float var24 = 0.0F;
         float var26;
         var22 = (var26 = var1 - var24) == 0.0F ? 0 : (var26 < 0.0F ? -1 : 1);
         if (var22 == 0) {
            float var25 = 0.0F;
            float var27;
            var22 = (var27 = var2 - var25) == 0.0F ? 0 : (var27 < 0.0F ? -1 : 1);
            if (var22 == 0) {
               var22 = 1;
               break label16;
            }
         }

         var22 = 0;
      }

      this.flag2 = (var22 != 0);
      boolean var14 = this.flag2;
      if (var14) {
         vmHelper_3(this);
      }
   }

   public void retarget() {
      byte var3 = 0;
      this.flag1 = (var3 != 0);
   }

   public void onAttack() {
      byte var3 = 0;
      this.intVal1 = var3;
   }

   public float[] step(float var1, float var2, double[] var3, float var4, boolean var5, int var6, double var7) {
      float[] var9 = this.step(var1, var2, var3, var3, var4, var5, var6, var7);
      return var9;
   }

   public float[] step(float var1, float var2, double[] var3, double[] var4, float var5, boolean var6, int var7, double var8) {
      float var54;
      vmHelper_4(this, var1, var2, var3, var6);
      HolyFakeNetwork var18 = this.field1;
      HolyFakeState var20 = this.field2;
      float[] var22 = this.field4;
      var18.step(var20, var22);
      boolean var36 = vmHelper_6(this, var1, var2, var4, var5, var7, var8);
      if (!var36) {
         vmHelper_2(this);
      }

      float var10;
      float var12;
      label38: {
         float var37 = 0.0F;
         var10 = var37;
         float var38 = 0.0F;
         var12 = var38;
         float[] var39 = this.field5;
         byte var61 = 0;
         float var40 = var39[var61];
         float var62 = 0.0F;
         float var97;
         int var41 = (var97 = var40 - var62) == 0.0F ? 0 : (var97 < 0.0F ? -1 : 1);
         if (var41 == 0) {
            float[] var42 = this.field5;
            byte var63 = 1;
            float var43 = var42[var63];
            float var64 = 0.0F;
            float var98;
            int var44 = (var98 = var43 - var64) == 0.0F ? 0 : (var98 < 0.0F ? -1 : 1);
            if (var44 == 0) {
               float var90 = 0.0F;
               this.floatVal7 = var90;
               this.floatVal6 = var90;
               break label38;
            }
         }

         float[] var45 = this.field5;
         byte var65 = 0;
         float var46 = var45[var65];
         float var66 = this.floatVal6;
         float var47 = var46 + var66;
         float[] var48 = this.field5;
         byte var67 = 1;
         float var49 = var48[var67];
         float var68 = this.floatVal7;
         float var50 = var49 + var68;
         float var51 = quantize(var47, var5);
         var10 = var51;
         float var52 = quantize(var50, var5);
         var12 = var52;
         float var86 = 0.0F;
         float var99;
         int var69 = (var99 = var5 - var86) == 0.0F ? 0 : (var99 < 0.0F ? -1 : 1);
         float var71;
         if (var69 > 0) {
            float var70 = var47 - var51;
            float var87 = -var5;
            var71 = vmHelper_5(var70, var87, var5);
         } else {
            var71 = 0.0F;
         }

         this.floatVal6 = var71;
         float var88 = 0.0F;
         float var100;
         int var72 = (var100 = var5 - var88) == 0.0F ? 0 : (var100 < 0.0F ? -1 : 1);
         float var74;
         if (var72 > 0) {
            float var73 = var50 - var52;
            float var89 = -var5;
            var74 = vmHelper_5(var73, var89, var5);
         } else {
            var74 = 0.0F;
         }

         this.floatVal7 = var74;
      }

      label29: {
         float var53 = var2 + var12;
         float var75 = -90.0F;
         float var91 = 90.0F;
         var54 = vmHelper_5(var53, var75, var91);
         float var76 = this.floatVal3;
         double var77 = var76;
         float var92 = this.floatVal4;
         double var93 = var92;
         double var78 = Math.hypot(var77, var93);
         float var79 = (float)var78;
         this.floatVal5 = var79;
         this.floatVal3 = var10;
         float var80 = var54 - var2;
         this.floatVal4 = var80;
         float var55 = this.floatVal3;
         float var81 = 0.0F;
         float var101;
         int var56 = (var101 = var55 - var81) == 0.0F ? 0 : (var101 < 0.0F ? -1 : 1);
         if (var56 == 0) {
            float var57 = this.floatVal4;
            float var82 = 0.0F;
            float var102;
            int var58 = (var102 = var57 - var82) == 0.0F ? 0 : (var102 < 0.0F ? -1 : 1);
            if (var58 == 0) {
               int var84 = this.intVal2;
               byte var94 = 1;
               int var85 = var84 + var94;
               this.intVal2 = var85;
               break label29;
            }
         }

         byte var83 = 0;
         this.flag2 = (var83 != 0);
      }

      byte var59 = 2;
      float[] var60 = new float[var59];
      byte var95 = 0;
      float var24 = var1 + var10;
      var60[var95] = var24;
      byte var96 = 1;
      var60[var96] = var54;
      return var60;
   }

   public static float envelope(float[] var0, float var1) {
      float[] var8 = CONST9;
      int var10 = 0;
      float var22 = var8[var10];
      float var47;
      int var6 = (var47 = var1 - var22) == 0.0F ? 0 : (var47 < 0.0F ? -1 : 1);
      if (var6 <= 0) {
         byte var36 = 0;
         return var0[var36];
      } else {
         int var17 = 1;
         int var2 = var17;

         while (true) {
            var8 = CONST9;
            int var24 = Array.getLength(var8);
            if (var2 >= var24) {
               int var34 = Array.getLength(var0);
               var10 = (byte)1;
               int var35 = var34 - var10;
               return var0[var35];
            }

            var8 = CONST9;
            float var26 = var8[var2];
            float var48;
            var17 = (var48 = var1 - var26) == 0.0F ? 0 : (var48 < 0.0F ? -1 : 1);
            if (var17 <= 0) {
               var8 = CONST9;
               int var12 = 1;
               var10 = var2 - var12;
               float var28 = var8[var10];
               float var19 = var1 - var28;
               var8 = CONST9;
               float var30 = var8[var2];
               float[] var38 = CONST9;
               int var14 = 1;
               var12 = var2 - var14;
               float var39 = var38[var12];
               float var31 = var30 - var39;
               float var20 = var19 / var31;
               byte var40 = 1;
               int var32 = var2 - var40;
               float var21 = var0[var32];
               float var41 = var0[var2];
               byte var16 = 1;
               var14 = var2 - var16;
               float var45 = var0[var14];
               float var42 = var41 - var45;
               float var33 = var20 * var42;
               return var21 + var33;
            }

            var2++;
         }
      }
   }

   public static float quantize(float var0, float var1) {
      float var4 = 0.0F;
      float var9;
      int var2 = (var9 = var1 - var4) == 0.0F ? 0 : (var9 < 0.0F ? -1 : 1);
      float var8;
      if (var2 > 0) {
         float var5 = var0 / var1;
         var2 = Math.round(var5);
         float var7 = var2;
         var8 = var7 * var1;
      } else {
         var8 = var0;
      }

      return var8;
   }

   public static float miss(double[] var0, float var1, float var2) {
      byte var31 = 0;
      double var29 = var0[var31];
      byte var33 = 3;
      double var65 = var0[var33];
      var29 += var65;
      double var66 = 0.5;
      var29 *= var66;
      var31 = 1;
      double var37 = var0[var31];
      var33 = 4;
      double var68 = var0[var33];
      double var38 = var37 + var68;
      double var69 = 0.5;
      double var39 = var38 * var69;
      var31 = 2;
      double var40 = var0[var31];
      var33 = 5;
      double var71 = var0[var33];
      double var41 = var40 + var71;
      double var72 = 0.5;
      double var42 = var41 * var72;
      double var43 = Math.hypot(var29, var42);
      double var73 = 0.05;
      double var44 = Math.max(var43, var73);
      var29 = Math.atan2(var42, var29);
      var29 = Math.toDegrees(var29);
      float var47 = (float)var29;
      float var74 = 90.0F;
      float var48 = var47 - var74;
      var31 = 3;
      var29 = var0[var31];
      var33 = 0;
      double var76 = var0[var33];
      var29 -= var76;
      double var77 = 0.5;
      var29 *= var77;
      var29 = Math.atan2(var29, var44);
      var29 = Math.toDegrees(var29);
      float var54 = (float)var29;
      var31 = 1;
      var29 = var0[var31];
      float var56 = pitchTo(var29, var44);
      var33 = 4;
      double var79 = var0[var33];
      float var80 = pitchTo(var79, var44);
      float var57 = var56 - var80;
      float var81 = 0.5F;
      float var58 = var57 * var81;
      float var59 = 0.0F;
      float var82 = var48 - var1;
      float var83 = wrap(var82);
      float var84 = Math.abs(var83);
      float var85 = var84 - var54;
      float var60 = Math.max(var59, var85);
      float var61 = 0.0F;
      float var86 = pitchTo(var39, var44);
      float var87 = var86 - var2;
      float var88 = Math.abs(var87);
      float var89 = var88 - var58;
      float var62 = Math.max(var61, var89);
      var29 = var60;
      double var90 = var62;
      var29 = Math.hypot(var29, var90);
      return (float)var29;
   }

   public static double distance(double[] var0) {
      byte var15 = 0;
      double var13 = var0[var15];
      double var30 = 0.0;
      var13 = Math.max(var13, var30);
      byte var17 = 3;
      double var31 = var0[var17];
      double var32 = -var31;
      var13 = Math.max(var13, var32);
      var15 = 1;
      double var21 = var0[var15];
      double var34 = 0.0;
      double var22 = Math.max(var21, var34);
      var17 = 4;
      double var35 = var0[var17];
      double var36 = -var35;
      double var23 = Math.max(var22, var36);
      var15 = 2;
      double var24 = var0[var15];
      double var38 = 0.0;
      double var25 = Math.max(var24, var38);
      var17 = 5;
      double var39 = var0[var17];
      double var40 = -var39;
      double var26 = Math.max(var25, var40);
      var13 *= var13;
      double var41 = var23 * var23;
      var13 += var41;
      double var42 = var26 * var26;
      var13 += var42;
      return Math.sqrt(var13);
   }

   public static boolean rayHits(double[] var0, float var1, float var2, double var3) {
      int var35 = 0;
      double var33 = var0[var35];
      double var76 = 0.0;
      double var108;
      int var43 = (var108 = var33 - var76) == 0.0 ? 0 : (var108 < 0.0 ? -1 : 1);
      if (var43 <= 0) {
         var33 = 0.0;
         byte var37 = 3;
         double var77 = var0[var37];
         double var109;
         int var45 = (var109 = var33 - var77) == 0.0 ? 0 : (var109 < 0.0 ? -1 : 1);
         if (var45 < 0) {
            var35 = (byte)1;
            var33 = var0[var35];
            double var79 = 0.0;
            double var110;
            int var47 = (var110 = var33 - var79) == 0.0 ? 0 : (var110 < 0.0 ? -1 : 1);
            if (var47 <= 0) {
               var33 = 0.0;
               var37 = 4;
               double var80 = var0[var37];
               double var111;
               int var49 = (var111 = var33 - var80) == 0.0 ? 0 : (var111 < 0.0 ? -1 : 1);
               if (var49 < 0) {
                  var35 = (byte)2;
                  var33 = var0[var35];
                  double var82 = 0.0;
                  double var112;
                  int var51 = (var112 = var33 - var82) == 0.0 ? 0 : (var112 < 0.0 ? -1 : 1);
                  if (var51 <= 0) {
                     var33 = 0.0;
                     var37 = 5;
                     double var83 = var0[var37];
                     double var113;
                     int var53 = (var113 = var33 - var83) == 0.0 ? 0 : (var113 < 0.0 ? -1 : 1);
                     if (var53 < 0) {
                        return true;
                     }
                  }
               }
            }
         }
      }

      var33 = var1;
      var33 = Math.toRadians(var33);
      double var56 = var2;
      double var57 = Math.toRadians(var56);
      byte var58 = 3;
      double[] var59 = new double[var58];
      int var95 = 0;
      double var39 = Math.sin(var33);
      var39 = -var39;
      double var41 = Math.cos(var57);
      var39 *= var41;
      var59[var95] = var39;
      var95 = (byte)1;
      var39 = Math.sin(var57);
      var39 = -var39;
      var59[var95] = var39;
      var95 = (byte)2;
      var39 = Math.cos(var33);
      var41 = Math.cos(var57);
      var39 *= var41;
      var59[var95] = var39;
      double[] var13 = var59;
      var33 = 0.0;
      double var15 = var33;
      double var19 = var3;
      byte var61 = 0;
      int var23 = var61;

      while (true) {
         var35 = (byte)3;
         if (var23 >= var35) {
            return true;
         }

         var33 = var13[var23];
         var33 = Math.abs(var33);
         double var85 = 1.0E-9;
         double var114;
         int var64 = (var114 = var33 - var85) == 0.0 ? 0 : (var114 < 0.0 ? -1 : 1);
         if (var64 < 0) {
            var33 = 0.0;
            double var86 = var0[var23];
            double var115;
            int var66 = (var115 = var33 - var86) == 0.0 ? 0 : (var115 < 0.0 ? -1 : 1);
            if (var66 < 0) {
               break;
            }

            var33 = 0.0;
            byte var106 = 3;
            var95 = var23 + var106;
            double var87 = var0[var95];
            double var116;
            int var68 = (var116 = var33 - var87) == 0.0 ? 0 : (var116 < 0.0 ? -1 : 1);
            if (var68 > 0) {
               break;
            }
         } else {
            var33 = var0[var23];
            double var88 = var13[var23];
            var33 /= var88;
            byte var99 = 3;
            var35 = var23 + var99;
            double var71 = var0[var35];
            double var90 = var13[var23];
            double var72 = var71 / var90;
            double var91 = Math.min(var33, var72);
            double var73 = Math.max(var15, var91);
            var15 = var73;
            double var92 = Math.max(var33, var72);
            var33 = Math.min(var19, var92);
            var19 = var33;
            double var117;
            int var75 = (var117 = var73 - var33) == 0.0 ? 0 : (var117 < 0.0 ? -1 : 1);
            if (var75 > 0) {
               return false;
            }
         }

         var23++;
      }

      return false;
   }

   public static float pitchTo(double var0, double var2) {

      double var4 = Math.atan2(var0, var2);
      var4 = Math.toDegrees(var4);
      var4 = -var4;
      return (float)var4;
   }

   public static float wrap(float var0) {

      float var5 = 360.0F;
      float var3 = var0 % var5;
      float var1 = var3;
      var5 = 180.0F;
      float var14;
      int var6 = (var14 = var3 - var5) == 0.0F ? 0 : (var14 < 0.0F ? -1 : 1);
      if (var6 >= 0) {
         var5 = 360.0F;
         var3 -= var5;
         var1 = var3;
      }

      var5 = -180.0F;
      float var15;
      int var8 = (var15 = var1 - var5) == 0.0F ? 0 : (var15 < 0.0F ? -1 : 1);
      if (var8 < 0) {
         var5 = 360.0F;
         var3 = var1 + var5;
         var1 = var3;
      }

      return var1;
   }

   public void method_3212(HolyFakeNetwork var1, Random var2) {

      byte var5 = 15;
      float[] var6 = new float[var5];
      this.field4 = var6;
      var5 = 2;
      float[] var8 = new float[var5];
      this.field5 = var8;
      var5 = 30;
      this.intVal1 = var5;
      this.field1 = var1;
      this.field3 = var2;
      HolyFakeState var10 = var1.newState();
      this.field2 = var10;
   }

   static {
      byte var2 = 9;
      float[] var9 = new float[var2];
      byte var6 = 0;
      float var8 = 0.0F;
      var9[var6] = var8;
      var6 = 1;
      var8 = 0.75F;
      var9[var6] = var8;
      var6 = 2;
      var8 = 1.5F;
      var9[var6] = var8;
      var6 = 3;
      var8 = 3.0F;
      var9[var6] = var8;
      var6 = 4;
      var8 = 6.0F;
      var9[var6] = var8;
      var6 = 5;
      var8 = 12.0F;
      var9[var6] = var8;
      var6 = 6;
      var8 = 24.0F;
      var9[var6] = var8;
      var6 = 7;
      var8 = 48.0F;
      var9[var6] = var8;
      var6 = 8;
      var8 = 96.0F;
      var9[var6] = var8;
      CONST9 = var9;
      var2 = 9;
      float[] var11 = new float[var2];
      var6 = 0;
      var8 = 17.2F;
      var11[var6] = var8;
      var6 = 1;
      var8 = 25.2F;
      var11[var6] = var8;
      var6 = 2;
      var8 = 26.7F;
      var11[var6] = var8;
      var6 = 3;
      var8 = 34.3F;
      var11[var6] = var8;
      var6 = 4;
      var8 = 41.4F;
      var11[var6] = var8;
      var6 = 5;
      var8 = 54.4F;
      var11[var6] = var8;
      var6 = 6;
      var8 = 75.3F;
      var11[var6] = var8;
      var6 = 7;
      var8 = 112.5F;
      var11[var6] = var8;
      var6 = 8;
      var8 = 164.3F;
      var11[var6] = var8;
      CONST10 = var11;
      var2 = 9;
      float[] var13 = new float[var2];
      var6 = 0;
      var8 = 17.2F;
      var13[var6] = var8;
      var6 = 1;
      var8 = 24.4F;
      var13[var6] = var8;
      var6 = 2;
      var8 = 27.2F;
      var13[var6] = var8;
      var6 = 3;
      var8 = 31.2F;
      var13[var6] = var8;
      var6 = 4;
      var8 = 35.8F;
      var13[var6] = var8;
      var6 = 5;
      var8 = 47.1F;
      var13[var6] = var8;
      var6 = 6;
      var8 = 57.7F;
      var13[var6] = var8;
      var6 = 7;
      var8 = 78.2F;
      var13[var6] = var8;
      var6 = 8;
      var8 = 286.1F;
      var13[var6] = var8;
      CONST11 = var13;
      var2 = 8;
      float[] var15 = new float[var2];
      var6 = 0;
      var8 = 0.408F;
      var15[var6] = var8;
      var6 = 1;
      var8 = 0.592F;
      var15[var6] = var8;
      var6 = 2;
      var8 = 0.767F;
      var15[var6] = var8;
      var6 = 3;
      var8 = 0.899F;
      var15[var6] = var8;
      var6 = 4;
      var8 = 0.955F;
      var15[var6] = var8;
      var6 = 5;
      var8 = 0.979F;
      var15[var6] = var8;
      var6 = 6;
      var8 = 0.986F;
      var15[var6] = var8;
      var6 = 7;
      var8 = 1.0F;
      var15[var6] = var8;
      CONST19 = var15;
   }

   public static float vmHelper_1(Object var0, float var1, float var2) {
      int var28;
      int var67;
      float var64;
      float var59;
      float prevSpeed;
      label46: {
         float var22 = ((HolyFakeController)var0).floatVal3;
         double var20 = var22;
         float var13 = ((HolyFakeController)var0).floatVal4;
         double var42 = var13;
         double var21 = Math.hypot(var20, var42);
         prevSpeed = (float)var21;
         boolean var23 = ((HolyFakeController)var0).flag2;
         if (var23) {
            int var24 = ((HolyFakeController)var0).intVal2;
            int var43 = ((HolyFakeController)var0).intVal3;
            if (var24 >= var43) {
               float[] var25 = ((HolyFakeController)var0).field4;
               byte var44 = 10;
               float rayHit = var25[var44];
               var13 = 0.0F;
               float var85;
               int var27 = (var85 = rayHit - var13) == 0.0F ? 0 : (var85 < 0.0F ? -1 : 1);
               if (var27 == 0) {
                  var28 = 1;
                  break label46;
               }
            }
         }

         var28 = 0;
      }

      double var29 = var1;
      double var46 = var2;
      double var30 = Math.hypot(var29, var46);
      float var31 = (float)var30;
      float var47 = ((HolyFakeController)var0).floatVal3;
      float var32 = var1 - var47;
      double var33 = var32;
      float var15 = ((HolyFakeController)var0).floatVal4;
      float var48 = var2 - var15;
      var46 = var48;
      double var34 = Math.hypot(var33, var46);
      float var35 = (float)var34;
      float var36 = 0.0F;
      float[] var69 = CONST10;
      var15 = envelope(var69, prevSpeed);
      float var50 = var31 - var15;
      float var37 = Math.max(var36, var50);
      float var51 = 0.0F;
      float[] var17 = CONST11;
      float var83 = envelope(var17, prevSpeed);
      var15 = var35 - var83;
      float var52 = Math.max(var51, var15);
      float var38 = var37 + var52;
      var15 = 32.0F;
      float var86;
      int var53 = (var86 = prevSpeed - var15) == 0.0F ? 0 : (var86 < 0.0F ? -1 : 1);
      float var55;
      if (var53 >= 0) {
         float var54 = 0.0F;
         var15 = 0.38F;
         var15 -= var31;
         var55 = Math.max(var54, var15);
      } else {
         var55 = 0.0F;
      }

      float penalty = var38 + var55;
      label39: {
         var15 = 0.0F;
         float var87;
         int var56 = (var87 = prevSpeed - var15) == 0.0F ? 0 : (var87 < 0.0F ? -1 : 1);
         if (var56 == 0) {
            float var57 = ((HolyFakeController)var0).floatVal5;
            var15 = 2.0F;
            float var88;
            int var58 = (var88 = var57 - var15) == 0.0F ? 0 : (var88 < 0.0F ? -1 : 1);
            if (var58 >= 0) {
               float var60 = 0.0F;
               float var84 = 4.0F;
               var15 = var31 - var84;
               var59 = Math.max(var60, var15);
               break label39;
            }
         }

         var59 = 0.0F;
      }

      label34: {
         penalty += var59;
         float var61 = ((HolyFakeController)var0).floatVal5;
         var15 = 1.0F;
         float var89;
         int var62 = (var89 = var61 - var15) == 0.0F ? 0 : (var89 < 0.0F ? -1 : 1);
         if (var62 <= 0) {
            var15 = 8.0F;
            float var90;
            int var63 = (var90 = prevSpeed - var15) == 0.0F ? 0 : (var90 < 0.0F ? -1 : 1);
            if (var63 >= 0) {
               float var65 = 0.0F;
               var15 = 1.0F;
               var15 -= var31;
               var64 = Math.max(var65, var15);
               break label34;
            }
         }

         var64 = 0.0F;
      }

      label29: {
         penalty += var64;
         if (var28 != 0) {
            var15 = 0.0F;
            float var91;
            int var66 = (var91 = var31 - var15) == 0.0F ? 0 : (var91 < 0.0F ? -1 : 1);
            if (var66 == 0) {
               var67 = 1;
               break label29;
            }
         }

         var67 = 0;
      }

      float var68 = var67;
      return penalty + var68;
   }

   public static void vmHelper_2(Object var0) {
      float var11 = 0.0F;
      float var1 = var11;
      var11 = 0.0F;
      float var3 = var11;
      var11 = Float.POSITIVE_INFINITY;
      float var5 = var11;
      byte var22 = 0;
      int var7 = var22;

      while (true) {
         byte var13 = 32;
         if (var7 >= var13) {
            float[] var37 = ((HolyFakeController)var0).field5;
            var13 = 0;
            var37[var13] = var1;
            float[] var38 = ((HolyFakeController)var0).field5;
            var13 = 1;
            var38[var13] = var3;
            return;
         }

         HolyFakeNetwork var23 = ((HolyFakeController)var0).field1;
         HolyFakeState var39 = ((HolyFakeController)var0).field2;
         Random var15 = ((HolyFakeController)var0).field3;
         float var17 = 1.0F;
         float[] var19 = ((HolyFakeController)var0).field5;
         var23.sample(var39, var15, var17, var19);
         float[] var24 = ((HolyFakeController)var0).field5;
         var13 = 0;
         var11 = var24[var13];
         boolean var26 = Float.isFinite(var11);
         if (var26) {
            float[] var27 = ((HolyFakeController)var0).field5;
            var13 = 1;
            var11 = var27[var13];
            boolean var29 = Float.isFinite(var11);
            if (var29) {
               float[] var42 = ((HolyFakeController)var0).field5;
               byte var49 = 0;
               float var43 = var42[var49];
               float[] var50 = ((HolyFakeController)var0).field5;
               byte var52 = 1;
               float var51 = var50[var52];
               var11 = vmHelper_1(var0, var43, var51);
               float var44 = 0.0F;
               float var53;
               int var31 = (var53 = var11 - var44) == 0.0F ? 0 : (var53 < 0.0F ? -1 : 1);
               if (var31 == 0) {
                  return;
               }

               float var54;
               int var32 = (var54 = var11 - var5) == 0.0F ? 0 : (var54 < 0.0F ? -1 : 1);
               if (var32 < 0) {
                  var5 = var11;
                  float[] var33 = ((HolyFakeController)var0).field5;
                  var13 = 0;
                  var11 = var33[var13];
                  var1 = var11;
                  float[] var35 = ((HolyFakeController)var0).field5;
                  var13 = 1;
                  var11 = var35[var13];
                  var3 = var11;
               }
            }
         }

         var7++;
      }
   }

   public static void vmHelper_3(Object var0) {

      int var7 = 1;
      ((HolyFakeController)var0).intVal2 = var7;
      Random var5 = ((HolyFakeController)var0).field3;
      float var10 = var5.nextFloat();
      float var1 = var10;
      float[] var13 = CONST19;
      var7 = Array.getLength(var13);
      ((HolyFakeController)var0).intVal3 = var7;
      byte var11 = 0;
      int var3 = var11;

      while (true) {
         float[] var15 = CONST19;
         var7 = Array.getLength(var15);
         if (var3 >= var7) {
            break;
         }

         float[] var17 = CONST19;
         float var18 = var17[var3];
         float var20;
         int var12 = (var20 = var1 - var18) == 0.0F ? 0 : (var20 < 0.0F ? -1 : 1);
         if (var12 <= 0) {
            byte var9 = 1;
            var7 = var3 + var9;
            ((HolyFakeController)var0).intVal3 = var7;
            break;
         }

         var3++;
      }
   }

   public static void vmHelper_4(Object var0, float var1, float var2, Object var3, boolean var4) {
      float[] var91;
      float var170;
      int var35 = 0;
      double var33 = ((double[])var3)[var35];
      byte var37 = 3;
      double var92 = ((double[])var3)[var37];
      var33 += var92;
      double var93 = 0.5;
      var33 *= var93;
      var35 = (byte)1;
      double var47 = ((double[])var3)[var35];
      var37 = 4;
      double var95 = ((double[])var3)[var37];
      double var48 = var47 + var95;
      double var96 = 0.5;
      double var49 = var48 * var96;
      var35 = (byte)2;
      double var50 = ((double[])var3)[var35];
      var37 = 5;
      double var98 = ((double[])var3)[var37];
      double var51 = var50 + var98;
      double var99 = 0.5;
      double var52 = var51 * var99;
      double var53 = Math.hypot(var33, var52);
      double var100 = 0.05;
      double var54 = Math.max(var53, var100);
      var33 = Math.atan2(var52, var33);
      var33 = Math.toDegrees(var33);
      float var57 = (float)var33;
      float var101 = 90.0F;
      float var58 = var57 - var101;
      float var59 = pitchTo(var49, var54);
      var35 = (byte)3;
      var33 = ((double[])var3)[var35];
      var37 = 0;
      double var103 = ((double[])var3)[var37];
      var33 -= var103;
      double var104 = 0.5;
      var33 *= var104;
      var33 = Math.atan2(var33, var54);
      var33 = Math.toDegrees(var33);
      float var65 = (float)var33;
      var35 = (byte)1;
      var33 = ((double[])var3)[var35];
      float var67 = pitchTo(var33, var54);
      var37 = 4;
      double var106 = ((double[])var3)[var37];
      float var107 = pitchTo(var106, var54);
      float var68 = var67 - var107;
      float var108 = 0.5F;
      float var69 = var68 * var108;
      boolean var70 = ((HolyFakeController)var0).flag1;
      float var73;
      if (var70) {
         float var109 = ((HolyFakeController)var0).floatVal1;
         float var71 = var58 - var109;
         float var72 = wrap(var71);
         float var110 = -45.0F;
         float var136 = 45.0F;
         var73 = vmHelper_5(var72, var110, var136);
      } else {
         var73 = 0.0F;
      }

      boolean var74 = ((HolyFakeController)var0).flag1;
      float var76;
      if (var74) {
         float var111 = ((HolyFakeController)var0).floatVal2;
         float var75 = var59 - var111;
         float var112 = -45.0F;
         float var137 = 45.0F;
         var76 = vmHelper_5(var75, var112, var137);
      } else {
         var76 = 0.0F;
      }

      float[] var77 = ((HolyFakeController)var0).field4;
      var35 = (byte)0;
      float var138 = var58 - var1;
      float var139 = wrap(var138);
      float var39 = 45.0F;
      float var140 = var139 / var39;
      var77[var35] = var140;
      float[] var78 = ((HolyFakeController)var0).field4;
      var35 = (byte)1;
      float var141 = var59 - var2;
      var39 = 30.0F;
      float var142 = var141 / var39;
      var78[var35] = var142;
      float[] var79 = ((HolyFakeController)var0).field4;
      var35 = (byte)2;
      var39 = 20.0F;
      float var143 = var65 / var39;
      var79[var35] = var143;
      float[] var80 = ((HolyFakeController)var0).field4;
      var35 = (byte)3;
      var39 = 30.0F;
      float var144 = var69 / var39;
      var80[var35] = var144;
      float[] var81 = ((HolyFakeController)var0).field4;
      var35 = (byte)4;
      var39 = 10.0F;
      float var145 = var73 / var39;
      var81[var35] = var145;
      float[] var82 = ((HolyFakeController)var0).field4;
      var35 = (byte)5;
      var39 = 5.0F;
      float var146 = var76 / var39;
      var82[var35] = var146;
      float[] var83 = ((HolyFakeController)var0).field4;
      var35 = (byte)6;
      double var147 = distance((double[])var3);
      double var178 = 6.0;
      double var148 = Math.min(var147, var178);
      float var149 = (float)var148;
      var39 = 3.0F;
      float var150 = var149 / var39;
      var83[var35] = var150;
      float[] var84 = ((HolyFakeController)var0).field4;
      var35 = (byte)7;
      var39 = 45.0F;
      float var151 = var2 / var39;
      var84[var35] = var151;
      float[] var85 = ((HolyFakeController)var0).field4;
      var35 = (byte)8;
      float var152 = ((HolyFakeController)var0).floatVal3;
      var39 = 10.0F;
      float var153 = var152 / var39;
      var39 = -8.0F;
      float var41 = 8.0F;
      float var154 = vmHelper_5(var153, var39, var41);
      var85[var35] = var154;
      float[] var86 = ((HolyFakeController)var0).field4;
      var35 = (byte)9;
      float var155 = ((HolyFakeController)var0).floatVal4;
      var39 = 5.0F;
      float var156 = var155 / var39;
      var39 = -8.0F;
      var41 = 8.0F;
      float var157 = vmHelper_5(var156, var39, var41);
      var86[var35] = var157;
      float[] var87 = ((HolyFakeController)var0).field4;
      var35 = (byte)10;
      double var43 = 5.0;
      int var158 = rayHits((double[])var3, var1, var2, var43) ? 1 : 0;
      float var159;
      if (var158 != 0) {
         var159 = 1.0F;
      } else {
         var159 = 0.0F;
      }

      var87[var35] = var159;
      float[] var88 = ((HolyFakeController)var0).field4;
      var35 = (byte)11;
      var158 = ((HolyFakeController)var0).intVal1;
      byte var185 = 30;
      var158 = Math.min(var158, var185);
      float var162 = var158;
      var39 = 15.0F;
      float var163 = var162 / var39;
      var88[var35] = var163;
      float[] var89 = ((HolyFakeController)var0).field4;
      var35 = (byte)12;
      float var164;
      if (var4) {
         var164 = 1.0F;
      } else {
         var164 = 0.0F;
      }

      label31: {
         var89[var35] = var164;
         float[] var90 = ((HolyFakeController)var0).field4;

         var35 = (byte)13;
         float var165 = 1.0F;
         var90[var35] = var165;
         var91 = ((HolyFakeController)var0).field4;
         var35 = (byte)14;
         float var166 = ((HolyFakeController)var0).floatVal3;
         var39 = 0.0F;
         float var190;
         var158 = (var190 = var166 - var39) == 0.0F ? 0 : (var190 < 0.0F ? -1 : 1);
         if (var158 == 0) {
            float var168 = ((HolyFakeController)var0).floatVal4;
            var39 = 0.0F;
            float var191;
            var158 = (var191 = var168 - var39) == 0.0F ? 0 : (var191 < 0.0F ? -1 : 1);
            if (var158 == 0) {
               var170 = 1.0F;
               break label31;
            }
         }

         var170 = 0.0F;
      }

      var91[var35] = var170;
      ((HolyFakeController)var0).floatVal1 = var58;
      ((HolyFakeController)var0).floatVal2 = var59;
      var35 = (byte)1;
      ((HolyFakeController)var0).flag1 = (var35 != 0);
      var35 = ((HolyFakeController)var0).intVal1;
      byte var171 = 1;
      var35 += var171;
      var171 = 31;
      var35 = Math.min(var35, var171);
      ((HolyFakeController)var0).intVal1 = var35;
   }

   public static float vmHelper_5(float var0, float var1, float var2) {
      float var7;
      int var3 = (var7 = var0 - var1) == 0.0F ? 0 : (var7 < 0.0F ? -1 : 1);
      float var6;
      if (var3 < 0) {
         var6 = var1;
      } else {
         var6 = Math.min(var0, var2);
      }

      return var6;
   }

   public static boolean vmHelper_6(Object var0, float var1, float var2, Object var3, float var4, int var5, double var6) {
      float var24 = 0.0F;
      float var10 = var24;
      byte var8;
      if (var5 <= 0) {
         byte var33 = 8;
         var8 = var33;
      } else {
         byte var26 = 2;
         if (var5 > var26) {
            return false;
         }

         byte var34 = 4;
         var8 = var34;
         var24 = miss((double[])var3, var1, var2);
         var10 = var24;
      }

      byte var36 = 0;
      byte var12 = var36;
      var24 = 0.0F;
      float var14 = var24;
      var24 = 0.0F;
      float var16 = var24;
      byte var39 = 0;
      int var18 = var39;

      while (true) {
         if (var18 >= var8) {
            float[] var67 = ((HolyFakeController)var0).field5;
            byte var91 = 0;
            var67[var91] = var14;
            float[] var68 = ((HolyFakeController)var0).field5;
            var91 = 1;
            var68[var91] = var16;
            return (var12 != 0);
         }

         HolyFakeNetwork var40 = ((HolyFakeController)var0).field1;
         HolyFakeState var69 = ((HolyFakeController)var0).field2;
         Random var28 = ((HolyFakeController)var0).field3;
         float var30 = 1.0F;
         float[] var32 = ((HolyFakeController)var0).field5;
         var40.sample(var69, var28, var30, var32);
         float[] var41 = ((HolyFakeController)var0).field5;
         byte var70 = 0;
         var24 = var41[var70];
         boolean var43 = Float.isFinite(var24);
         if (var43) {
            float[] var44 = ((HolyFakeController)var0).field5;
            byte var71 = 1;
            var24 = var44[var71];
            boolean var46 = Float.isFinite(var24);
            if (var46) {
               float[] var72 = ((HolyFakeController)var0).field5;
               byte var93 = 0;
               float var73 = var72[var93];
               float[] var94 = ((HolyFakeController)var0).field5;
               byte var101 = 1;
               float var95 = var94[var101];
               var24 = vmHelper_1(var0, var73, var95);
               float var74 = 0.0F;
               float var102;
               int var48 = (var102 = var24 - var74) == 0.0F ? 0 : (var102 < 0.0F ? -1 : 1);
               if (var48 <= 0) {
                  if (var12 == 0) {
                     byte var49 = 1;
                     var12 = var49;
                     float[] var50 = ((HolyFakeController)var0).field5;
                     byte var75 = 0;
                     var24 = var50[var75];
                     var14 = var24;
                     float[] var52 = ((HolyFakeController)var0).field5;
                     byte var76 = 1;
                     var24 = var52[var76];
                     var16 = var24;
                  }

                  float var20;
                  float var22;
                  label43: {
                     var20 = var1;
                     var22 = var2;
                     float[] var54 = ((HolyFakeController)var0).field5;
                     byte var77 = 0;
                     var24 = var54[var77];
                     float var78 = 0.0F;
                     float var103;
                     int var56 = (var103 = var24 - var78) == 0.0F ? 0 : (var103 < 0.0F ? -1 : 1);
                     if (var56 == 0) {
                        float[] var57 = ((HolyFakeController)var0).field5;
                        byte var79 = 1;
                        var24 = var57[var79];
                        float var80 = 0.0F;
                        float var104;
                        int var59 = (var104 = var24 - var80) == 0.0F ? 0 : (var104 < 0.0F ? -1 : 1);
                        if (var59 == 0) {
                           break label43;
                        }
                     }

                     float[] var81 = ((HolyFakeController)var0).field5;
                     byte var96 = 0;
                     float var82 = var81[var96];
                     float var97 = ((HolyFakeController)var0).floatVal6;
                     float var83 = var82 + var97;
                     float var84 = quantize(var83, var4);
                     var24 = var1 + var84;
                     var20 = var24;
                     float[] var85 = ((HolyFakeController)var0).field5;
                     byte var98 = 1;
                     float var86 = var85[var98];
                     float var99 = ((HolyFakeController)var0).floatVal7;
                     float var87 = var86 + var99;
                     float var88 = quantize(var87, var4);
                     var24 = var2 + var88;
                     float var89 = -90.0F;
                     float var100 = 90.0F;
                     var24 = vmHelper_5(var24, var89, var100);
                     var22 = var24;
                  }

                  if (var5 <= 0) {
                     boolean var63 = rayHits((double[])var3, var20, var22, var6);
                     if (var63) {
                        break;
                     }
                  } else {
                     float var90 = 0.0F;
                     float var105;
                     int var64 = (var105 = var10 - var90) == 0.0F ? 0 : (var105 < 0.0F ? -1 : 1);
                     if (var64 == 0) {
                        break;
                     }

                     var24 = miss((double[])var3, var20, var22);
                     float var106;
                     int var66 = (var106 = var24 - var10) == 0.0F ? 0 : (var106 < 0.0F ? -1 : 1);
                     if (var66 < 0) {
                        break;
                     }
                  }
               }
            }
         }

         var18++;
      }

      return true;
   }
}
