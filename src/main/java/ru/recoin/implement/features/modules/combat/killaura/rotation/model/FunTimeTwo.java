package ru.recoin.implement.features.modules.combat.killaura.rotation.model;

import java.lang.reflect.Array;
import java.util.Random;


public final class FunTimeTwo {
   static float wrapDegrees(float a) { a %= 360f; return a >= 180 ? a-360 : a < -180 ? a+360 : a; }
   public static double[] CONST1;
   public static double[] CONST2;
   public static final double CONST3 = 0.522;
   public static final double CONST4 = 0.813;
   public static final double CONST5 = 0.805;
   public static final double CONST6 = 0.05;
   public static final double CONST7 = 0.18;
   public static final double CONST8 = 0.13;
   public static final double CONST9 = 0.418;
   public static final double CONST10 = 0.34;
   public static final double CONST11 = 0.138;
   public static final double CONST12 = 0.041;
   public static final double CONST13 = 1.35;
   public static final double CONST14 = 0.6;
   public static final int CONST15 = 3;
   public static final double CONST16 = 0.3;
   public static double CONST17;
   public static final double CONST18 = 0.55;
   public Random field1;
   public boolean flag1;
   public float floatVal1;
   public float floatVal2;
   public int intVal1;
   public double doubleVal1;
   public double doubleVal2;

   public FunTimeTwo(Random var1) {
      this.method_1192(var1);
   }

   public void reset() {
      byte var3 = 0;
      this.flag1 = (var3 != 0);
      var3 = 0;
      this.intVal1 = var3;
      double var6 = 0.0;
      this.doubleVal1 = var6;
      double var7 = 0.0;
      this.doubleVal2 = var7;
   }

   public void onAttack() {

      byte var3 = 3;
      this.intVal1 = var3;
   }

   public RotationPair step(float var1, float var2, TargetFrame var3, boolean var4, boolean var5, float var6) {
      double var139;
      double var143;
      float var87 = var3.aimYaw();
      float var85 = var1 - var87;
      var85 = wrapDegrees(var85);
      double var106 = var85;
      var87 = var3.aimPitch();
      var85 = var2 - var87;
      double var108 = var85;
      boolean var109 = this.flag1;
      double var113;
      if (var109) {
         var85 = this.floatVal1;
         var87 = var3.aimYaw();
         var85 -= var87;
         var85 = wrapDegrees(var85);
         var113 = var85;
      } else {
         var113 = var106;
      }

      boolean var114 = this.flag1;
      double var117;
      if (var114) {
         var85 = this.floatVal2;
         var87 = var3.aimPitch();
         var85 -= var87;
         var117 = var85;
      } else {
         var117 = var108;
      }

      byte var186 = 1;
      this.flag1 = (var186 != 0);
      this.floatVal1 = var1;
      this.floatVal2 = var2;
      int var118 = this.intVal1;
      double var119;
      if (var118 > 0 || var5) {
         var119 = 1.35;
      } else if (var4) {
         var119 = 0.6;
      } else {
         var119 = 1.0;
      }

      int var120 = this.intVal1;
      if (var120 > 0) {
         int var187 = this.intVal1;
         byte var89 = 1;
         int var188 = var187 - var89;
         this.intVal1 = var188;
      }

      double var121 = 0.5;
      var87 = var3.halfWidth();
      double var190 = var87;
      double var122 = Math.max(var121, var190);
      double var123 = 0.5;
      var87 = var3.feet();
      float var246 = var3.top();
      var87 -= var246;
      double var193 = var87;
      double var247 = 0.5;
      double var194 = var193 * var247;
      double var124 = Math.max(var123, var194);
      double var125 = 0.813;
      double var126 = var125 * var119;
      double var248 = CONST17;
      double var195 = var122 / var248;
      double var249 = 0.55;
      double var91 = 1.0;
      double var196 = vmHelper_1(var195, var249, var91);
      double var127 = var126 * var196;
      Random var128 = this.field1;
      double var129 = var128.nextGaussian();
      double var130 = 0.3519749999999999;
      double var131 = Math.sqrt(var130);
      Random var132 = this.field1;
      double var133 = var132.nextDouble();
      double var197 = 0.05;
      double var336;
      int var134 = (var336 = var133 - var197) == 0.0 ? 0 : (var336 < 0.0 ? -1 : 1);
      byte var135;
      if (var134 < 0) {
         var135 = 1;
      } else {
         var135 = 0;
      }

      label80: {
         if (var135 == 0) {
            Random var136 = this.field1;
            double var137 = var136.nextDouble();
            double var198 = 0.18;
            double var337;
            int var138 = (var337 = var137 - var198) == 0.0 ? 0 : (var337 < 0.0 ? -1 : 1);
            if (var138 >= 0) {
               double[] var250 = CONST1;
               var91 = 0.805;
               var91 *= var129;
               Random var95 = this.field1;
               double var332 = var95.nextGaussian();
               double var93 = var131 * var332;
               var91 += var93;
               double var199 = vmHelper_4(this, var250, var91);
               var139 = var127 * var199;
               break label80;
            }
         }

         var139 = 0.0;
      }

      label75: {
         if (var135 == 0) {
            Random var140 = this.field1;
            double var141 = var140.nextDouble();
            double var200 = 0.13;
            double var338;
            int var142 = (var338 = var141 - var200) == 0.0 ? 0 : (var338 < 0.0 ? -1 : 1);
            if (var142 >= 0) {
               double[] var251 = CONST2;
               var91 = 0.805;
               var91 *= var129;
               Random var333 = this.field1;
               double var334 = var333.nextGaussian();
               double var320 = var131 * var334;
               var91 += var320;
               double var201 = vmHelper_4(this, var251, var91);
               var143 = var127 * var201;
               break label75;
            }
         }

         var143 = 0.0;
      }

      double var202 = 0.0;
      double var339;
      int var144 = (var339 = var139 - var202) == 0.0 ? 0 : (var339 < 0.0 ? -1 : 1);
      double var145;
      if (var144 == 0) {
         var145 = 0.0;
      } else {
         var91 = 0.418;
         double var321 = Math.abs(var113);
         var91 *= var321;
         var91 /= var122;
         double var203 = vmHelper_2(this, var113, var91);
         double var146 = var139 * var203;
         double var204 = 0.138;
         double var205 = var204 * var106;
         var145 = var146 - var205;
      }

      double var206 = 0.0;
      double var340;
      int var147 = (var340 = var143 - var206) == 0.0 ? 0 : (var340 < 0.0 ? -1 : 1);
      double var148;
      if (var147 == 0) {
         var148 = 0.0;
      } else {
         var91 = 0.34;
         double var322 = Math.abs(var117);
         var91 *= var322;
         var91 /= var124;
         double var207 = vmHelper_2(this, var117, var91);
         double var149 = var143 * var207;
         double var208 = 0.041;
         double var209 = var208 * var108;
         var148 = var149 - var209;
      }

      var87 = var3.centerYaw();
      var85 = var1 - var87;
      var85 = wrapDegrees(var85);
      double var152 = var85;
      double var211 = 0.3;
      float var297 = var3.halfWidth();
      float var298 = -var297;
      var91 = var298;
      float var323 = var3.halfWidth();
      double var324 = var323;
      double var252 = vmHelper_3(var152, var91, var324);
      double var212 = var211 * var252;
      double var153 = var145 - var212;
      double var97 = var153;
      double var213 = 0.3;
      double var253 = var2;
      float var300 = var3.top();
      var91 = var300;
      var323 = var3.feet();
      double var326 = var323;
      double var254 = vmHelper_3(var253, var91, var326);
      double var214 = var213 * var254;
      double var154 = var148 - var214;
      double var99 = var154;
      if (var5) {
         var85 = var3.feet();
         var87 = var3.top();
         var85 -= var87;
         double var157 = var85;
         double var158 = var152 + var153;
         double var159 = var2;
         double var160 = var159 + var154;
         boolean var161 = var3.occluded();
         double var102;
         double var104;
         if (var161) {
            var85 = var3.aimYaw();
            var87 = var3.centerYaw();
            var85 -= var87;
            var85 = wrapDegrees(var85);
            double var165 = var85;
            var246 = var3.halfWidth();
            double var256 = var246;
            var91 = 0.15;
            double var257 = var256 * var91;
            double var217 = var165 - var257;
            float var303 = var3.halfWidth();
            var91 = var303;
            double var327 = 0.15;
            var91 *= var327;
            double var258 = var165 + var91;
            double var166 = vmHelper_1(var158, var217, var258);
            var102 = var166;
            var87 = var3.aimPitch();
            double var219 = var87;
            var91 = 0.1;
            double var259 = var157 * var91;
            double var220 = var219 - var259;
            var246 = var3.aimPitch();
            double var261 = var246;
            double var328 = 0.1;
            var91 = var157 * var328;
            double var262 = var261 + var91;
            double var167 = vmHelper_1(var160, var220, var262);
            var104 = var167;
         } else {
            var87 = var3.halfWidth();
            var87 = -var87;
            double var223 = var87;
            double var263 = 0.85;
            double var224 = var223 * var263;
            var246 = var3.halfWidth();
            double var265 = var246;
            var91 = 0.85;
            double var266 = var265 * var91;
            double var168 = vmHelper_1(var158, var224, var266);
            var102 = var168;
            var87 = var3.top();
            double var226 = var87;
            var91 = 0.1;
            double var267 = var157 * var91;
            double var227 = var226 + var267;
            var246 = var3.feet();
            double var269 = var246;
            double var329 = 0.1;
            var91 = var157 * var329;
            double var270 = var269 - var91;
            double var169 = vmHelper_1(var160, var227, var270);
            var104 = var169;
         }

         double var170 = var102 - var152;
         var97 = var170;
         double var228 = var2;
         double var171 = var104 - var228;
         var99 = var171;
      }

      double var229 = -87.48002;
      double var271 = 87.48002;
      double var172 = vmHelper_1(var97, var229, var271);
      double var230 = -21.3000014;
      double var272 = -90.0;
      var91 = var2;
      double var273 = var272 - var91;
      double var231 = Math.max(var230, var273);
      double var274 = 21.3000014;
      var91 = 90.0;
      double var330 = var2;
      var91 -= var330;
      double var275 = Math.min(var274, var91);
      double var173 = vmHelper_1(var99, var231, var275);
      double var232 = 0.0;
      double var341;
      int var174 = (var341 = var172 - var232) == 0.0 ? 0 : (var341 < 0.0 ? -1 : 1);
      double var175;
      if (var174 == 0) {
         var175 = 0.0;
      } else {
         double var233 = this.doubleVal1;
         double var176 = var172 + var233;
         double var234 = var6;
         var175 = vmHelper_5(var176, var234);
      }

      double var235 = 0.0;
      double var342;
      int var177 = (var342 = var173 - var235) == 0.0 ? 0 : (var342 < 0.0 ? -1 : 1);
      double var178;
      if (var177 == 0) {
         var178 = 0.0;
      } else {
         double var236 = this.doubleVal2;
         double var179 = var173 + var236;
         double var237 = var6;
         var178 = vmHelper_5(var179, var237);
      }

      double var238 = 0.0;
      double var343;
      int var180 = (var343 = var172 - var238) == 0.0 ? 0 : (var343 < 0.0 ? -1 : 1);
      if (var180 != 0) {
         double var276 = this.doubleVal1;
         double var239 = var172 + var276;
         double var240 = var239 - var175;
         var246 = -var6;
         double var278 = var246;
         var91 = var6;
         double var241 = vmHelper_1(var240, var278, var91);
         this.doubleVal1 = var241;
      }

      double var242 = 0.0;
      double var344;
      int var181 = (var344 = var173 - var242) == 0.0 ? 0 : (var344 < 0.0 ? -1 : 1);
      if (var181 != 0) {
         double var279 = this.doubleVal2;
         double var243 = var173 + var279;
         double var244 = var243 - var178;
         var246 = -var6;
         double var281 = var246;
         var91 = var6;
         double var245 = vmHelper_1(var244, var281, var91);
         this.doubleVal2 = var245;
      }

      double var282 = var1;
      double var283 = var282 + var175;
      var246 = (float)var283;
      var91 = var2;
      var91 += var178;
      double var331 = -90.0;
      double var335 = 90.0;
      var91 = vmHelper_1(var91, var331, var335);
      float var319 = (float)var91;
      RotationPair var182 = new RotationPair(var246, var319);
      return var182;
   }

   public static double normalCdf(double var0) {
      double var14 = Math.abs(var0);
      double var16 = 2.0;
      var16 = Math.sqrt(var16);
      var14 /= var16;
      double var23 = 1.0;
      var16 = 1.0;
      double var18 = 0.3275911;
      var18 *= var14;
      var16 += var18;
      double var24 = var23 / var16;
      double var25 = 1.0;
      var16 = 1.061405429;
      var16 *= var24;
      var18 = 1.453152027;
      var16 -= var18;
      var16 *= var24;
      var18 = 1.421413741;
      var16 += var18;
      var16 *= var24;
      var18 = 0.284496736;
      var16 -= var18;
      var16 *= var24;
      var18 = 0.254829592;
      var16 += var18;
      var16 *= var24;
      var18 = -var14;
      var18 *= var14;
      var18 = Math.exp(var18);
      var16 *= var18;
      var14 = var25 - var16;
      var16 = 0.0;
      double var58;
      int var27 = (var58 = var0 - var16) == 0.0 ? 0 : (var58 < 0.0 ? -1 : 1);
      if (var27 >= 0) {
         double var28 = 0.5;
         var16 = 1.0;
         var16 += var14;
         var14 = var28 * var16;
      } else {
         double var30 = 0.5;
         var16 = 1.0;
         var16 -= var14;
         var14 = var30 * var16;
      }

      return var14;
   }

   public void method_1192(Random var1) {
      this.field1 = var1;
   }

   static {
      byte var2 = 21;
      double[] var10 = new double[var2];
      byte var6 = 0;
      double var8 = 1.0;
      var10[var6] = var8;
      var6 = 1;
      var8 = 1.0;
      var10[var6] = var8;
      var6 = 2;
      var8 = 1.0;
      var10[var6] = var8;
      var6 = 3;
      var8 = 1.5;
      var10[var6] = var8;
      var6 = 4;
      var8 = 1.5;
      var10[var6] = var8;
      var6 = 5;
      var8 = 2.0;
      var10[var6] = var8;
      var6 = 6;
      var8 = 2.0;
      var10[var6] = var8;
      var6 = 7;
      var8 = 2.5;
      var10[var6] = var8;
      var6 = 8;
      var8 = 2.5;
      var10[var6] = var8;
      var6 = 9;
      var8 = 2.5;
      var10[var6] = var8;
      var6 = 10;
      var8 = 3.0;
      var10[var6] = var8;
      var6 = 11;
      var8 = 3.5;
      var10[var6] = var8;
      var6 = 12;
      var8 = 4.0;
      var10[var6] = var8;
      var6 = 13;
      var8 = 4.92;
      var10[var6] = var8;
      var6 = 14;
      var8 = 5.0;
      var10[var6] = var8;
      var6 = 15;
      var8 = 6.5;
      var10[var6] = var8;
      var6 = 16;
      var8 = 7.5;
      var10[var6] = var8;
      var6 = 17;
      var8 = 8.0;
      var10[var6] = var8;
      var6 = 18;
      var8 = 8.55;
      var10[var6] = var8;
      var6 = 19;
      var8 = 10.5;
      var10[var6] = var8;
      var6 = 20;
      var8 = 14.0;
      var10[var6] = var8;
      CONST1 = var10;
      var2 = 21;
      double[] var12 = new double[var2];
      var6 = 0;
      var8 = 1.0;
      var12[var6] = var8;
      var6 = 1;
      var8 = 1.0;
      var12[var6] = var8;
      var6 = 2;
      var8 = 1.0;
      var12[var6] = var8;
      var6 = 3;
      var8 = 1.5;
      var12[var6] = var8;
      var6 = 4;
      var8 = 1.5;
      var12[var6] = var8;
      var6 = 5;
      var8 = 1.5;
      var12[var6] = var8;
      var6 = 6;
      var8 = 2.0;
      var12[var6] = var8;
      var6 = 7;
      var8 = 2.0;
      var12[var6] = var8;
      var6 = 8;
      var8 = 2.5;
      var12[var6] = var8;
      var6 = 9;
      var8 = 2.6;
      var12[var6] = var8;
      var6 = 10;
      var8 = 3.0;
      var12[var6] = var8;
      var6 = 11;
      var8 = 3.0;
      var12[var6] = var8;
      var6 = 12;
      var8 = 3.5;
      var12[var6] = var8;
      var6 = 13;
      var8 = 3.5;
      var12[var6] = var8;
      var6 = 14;
      var8 = 4.5;
      var12[var6] = var8;
      var6 = 15;
      var8 = 5.5;
      var12[var6] = var8;
      var6 = 16;
      var8 = 6.5;
      var12[var6] = var8;
      var6 = 17;
      var8 = 7.5;
      var12[var6] = var8;
      var6 = 18;
      var8 = 8.2;
      var12[var6] = var8;
      var6 = 19;
      var8 = 9.0;
      var12[var6] = var8;
      var6 = 20;
      var8 = 13.0;
      var12[var6] = var8;
      CONST2 = var12;
      double var13 = 0.3;
      double var4 = 1.62;
      double var14 = Math.atan2(var13, var4);
      double var15 = Math.toDegrees(var14);
      CONST17 = var15;
   }

   public static double vmHelper_1(double var0, double var2, double var4) {
      double var11;
      int var6 = (var11 = var0 - var2) == 0.0 ? 0 : (var11 < 0.0 ? -1 : 1);
      double var10;
      if (var6 < 0) {
         var10 = var2;
      } else {
         var10 = Math.min(var0, var4);
      }

      return var10;
   }

   public static double vmHelper_2(Object var0, double var1, double var3) {
      double var11 = 0.0;
      double var29;
      int var9 = (var29 = var1 - var11) == 0.0 ? 0 : (var29 < 0.0 ? -1 : 1);
      if (var9 == 0) {
         Random var23 = ((FunTimeTwo)var0).field1;
         boolean var24 = var23.nextBoolean();
         double var25;
         if (var24) {
            var25 = 1.0;
         } else {
            var25 = -1.0;
         }

         return var25;
      } else {
         double var17 = Math.signum(var1);
         double var18 = -var17;
         Random var19 = ((FunTimeTwo)var0).field1;
         double var20 = var19.nextDouble();
         var11 = 0.5;
         var11 += var3;
         double var13 = 0.5;
         double var15 = 0.97;
         var11 = vmHelper_1(var11, var13, var15);
         double var30;
         var9 = (var30 = var20 - var11) == 0.0 ? 0 : (var30 < 0.0 ? -1 : 1);
         double var22;
         if (var9 < 0) {
            var22 = var18;
         } else {
            var22 = -var18;
         }

         return var22;
      }
   }

   public static double vmHelper_3(double var0, double var2, double var4) {
      double var12;
      int var6 = (var12 = var0 - var2) == 0.0 ? 0 : (var12 < 0.0 ? -1 : 1);
      double var10;
      if (var6 < 0) {
         var10 = var0 - var2;
      } else {
         double var13;
         var6 = (var13 = var0 - var4) == 0.0 ? 0 : (var13 < 0.0 ? -1 : 1);
         if (var6 > 0) {
            var10 = var0 - var4;
         } else {
            var10 = 0.0;
         }
      }

      return var10;
   }

   public static double vmHelper_4(Object var0, Object var1, double var2) {
      double var14 = normalCdf(var2);
      double var16 = 0.0;
      double var18 = 1.0;
      var14 = vmHelper_1(var14, var16, var18);
      int var30 = Array.getLength(var1);
      byte var39 = 1;
      int var31 = var30 - var39;
      var16 = var31;
      var14 *= var16;
      int var24 = Array.getLength(var1);
      byte var33 = 2;
      int var25 = var24 - var33;
      int var34 = (int)var14;
      int var26 = Math.min(var25, var34);
      double var27 = ((double[])var1)[var26];
      byte var20 = 1;
      int var40 = var26 + var20;
      var16 = ((double[])var1)[var40];
      var18 = ((double[])var1)[var26];
      var16 -= var18;
      double var47 = var26;
      var18 = var14 - var47;
      var16 *= var18;
      var14 = var27 + var16;
      double var29 = 0.0;
      Random var43 = ((FunTimeTwo)var0).field1;
      var18 = var43.nextDouble();
      double var48 = 0.5;
      var18 -= var48;
      double var49 = 0.5;
      var18 *= var49;
      var16 = var14 + var18;
      return Math.max(var29, var16);
   }

   public static double vmHelper_5(double var0, double var2) {
      double var6 = 0.0;
      double var12;
      int var4 = (var12 = var2 - var6) == 0.0 ? 0 : (var12 < 0.0 ? -1 : 1);
      double var8;
      if (var4 <= 0) {
         var8 = var0;
      } else {
         double var9 = var0 / var2;
         long var10 = Math.round(var9);
         double var11 = var10;
         var8 = var11 * var2;
      }

      return var8;
   }
}
