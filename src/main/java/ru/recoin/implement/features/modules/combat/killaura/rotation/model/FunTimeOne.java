package ru.recoin.implement.features.modules.combat.killaura.rotation.model;

import java.lang.reflect.Array;
import java.util.Arrays;
import java.util.Random;

public final class FunTimeOne {
   public static final int CONST1 = 20;
   public static final float CONST2 = 0.05F;
   public static final float CONST3 = 45.0F;
   public static final float CONST4 = 0.9F;
   public static final float CONST5 = 0.55F;
   public static final float CONST6 = 2.5F;
   public static final float CONST7 = 0.3F;
   public static final float CONST8 = 3.5F;
   public static final int CONST9 = 3;
   public static final float CONST10 = 2.0F;
   public static final float CONST11 = 1.5F;
   public static final int CONST12 = 8;
   public Random field1;
   public FunTimeProfile field2;
   public float[] field3;
   public float[] field4;
   public float[] field5;
   public int intVal1;
   public float floatVal1;
   public float floatVal2;
   public float floatVal3;
   public float floatVal4;
   public float floatVal5;
   public float floatVal6;
   public float floatVal7;
   public float floatVal8;
   public float floatVal9;
   public float floatVal10;
   public float floatVal11;
   public float floatVal12;
   public float floatVal13;
   public float[] field6;
   public float[] field7;
   public float[] field8;
   public float[] field9;
   public float[] field10;
   public float[] field11;
   public boolean[] field12;
   public float floatVal14;
   public float floatVal15;
   public float floatVal16;
   public float floatVal17;
   public float floatVal18;
   public float floatVal19;
   public float floatVal20;
   public int intVal2;
   public int intVal3;
   public int intVal4;
   public boolean flag1;
   public MissDirection field13;
   public float floatVal21;
   public float floatVal22;
   public boolean flag2;
   public boolean flag3;

   public FunTimeOne(Random var1) {
      this.method_4714(var1);
   }

   public void reset(float var1, float var2) {
      int var31;
      label12: {
         int var5 = 0;
         this.intVal1 = var5;
         float var7 = 0.0F;
         this.floatVal4 = var7;
         this.floatVal3 = var7;
         Random var14 = this.field1;
         double var15 = var14.nextGaussian();
         double var34 = 0.1;
         double var16 = var15 * var34;
         double var17 = Math.exp(var16);
         float var18 = (float)var17;
         this.floatVal5 = var18;
         this.floatVal8 = var1;
         this.floatVal6 = var1;
         this.floatVal9 = var2;
         this.floatVal7 = var2;
         var7 = 0.0F;
         this.floatVal11 = var7;
         this.floatVal10 = var7;
         Random var19 = this.field1;
         double var20 = var19.nextGaussian();
         float var21 = (float)var20;
         FunTimeProfile var36 = this.field2;
         var7 = var36.floatVal22;
         float var22 = var21 * var7;
         this.floatVal12 = var22;
         Random var23 = this.field1;
         double var24 = var23.nextGaussian();
         float var25 = (float)var24;
         FunTimeProfile var38 = this.field2;
         var7 = var38.floatVal23;
         float var26 = var25 * var7;
         this.floatVal13 = var26;
         vmHelper_14(this);
         this.floatVal16 = var1;
         this.floatVal17 = var2;
         float var27 = vmHelper_6(var1, var2);
         this.floatVal18 = var27;
         var7 = 0.0F;
         this.floatVal20 = var7;
         this.floatVal19 = var7;
         var5 = (byte)0;
         this.intVal2 = var5;
         var7 = 0.0F;
         float var43;
         var5 = (var43 = var1 - var7) == 0.0F ? 0 : (var43 < 0.0F ? -1 : 1);
         if (var5 == 0) {
            var7 = 0.0F;
            float var44;
            var5 = (var44 = var2 - var7) == 0.0F ? 0 : (var44 < 0.0F ? -1 : 1);
            if (var5 == 0) {
               var31 = vmHelper_4(this);
               break label12;
            }
         }

         var31 = 0;
      }

      this.intVal3 = var31;
      byte var32 = 0;
      this.flag1 = (var32 != 0);
      var32 = 0;
      this.flag3 = (var32 != 0);
      vmHelper_1(this);
   }

   public void retarget() {
      int var3 = 0;
      this.intVal1 = var3;
      float var5 = 0.0F;
      this.floatVal4 = var5;
      this.floatVal3 = var5;
      vmHelper_14(this);
      var3 = (byte)0;
      this.flag1 = (var3 != 0);
      var3 = this.intVal3;
      int var13 = vmHelper_4(this);
      byte var7 = 1;
      int var14 = var13 + var7;
      var7 = 2;
      int var15 = var14 / var7;
      var3 = Math.max(var3, var15);
      this.intVal3 = var3;
   }

   public void onAttack() {
      MissDirection var3 = this.field13;
      MissDirection var5 = MissDirection.NONE;
      byte var6;
      if (var3 != var5) {
         var6 = 1;
      } else {
         var6 = 0;
      }

      this.flag3 = (var6 != 0);
      vmHelper_1(this);
   }

   public void onMiss() {

      byte var3 = 0;
      this.flag3 = (var3 != 0);
      vmHelper_1(this);
   }

   public void allowMiss(boolean var1) {

      this.flag2 = var1;
      if (!var1) {
         MissDirection var4 = MissDirection.NONE;
         this.field13 = var4;
         byte var5 = 0;
         this.flag3 = (var5 != 0);
      }
   }

   public boolean missCycle() {

      MissDirection var1 = this.field13;
      MissDirection var3 = MissDirection.NONE;
      byte var4;
      if (var1 != var3) {
         var4 = 1;
      } else {
         var4 = 0;
      }

      return (var4 != 0);
   }

   public float[] step(float var1, float var2, double[] var3, float var4, int var5, double var6) {
      int var141;
      int var150;
      float var145;
      float var143;
      byte var86 = 0;
      double var84 = var3[var86];
      byte var88 = 3;
      double var249 = var3[var88];
      var84 += var249;
      double var250 = 0.5;
      var84 *= var250;
      var86 = 2;
      double var118 = var3[var86];
      var88 = 5;
      double var252 = var3[var88];
      double var119 = var118 + var252;
      double var253 = 0.5;
      double var120 = var119 * var253;
      double var121 = Math.hypot(var84, var120);
      double var254 = 0.05;
      double var122 = Math.max(var121, var254);
      var84 = Math.atan2(var120, var84);
      var84 = Math.toDegrees(var84);
      float var125 = (float)var84;
      float var255 = 90.0F;
      float var126 = var125 - var255;
      var86 = 4;
      var84 = var3[var86];
      float var128 = HolyFakeController.pitchTo(var84, var122);
      var86 = 1;
      var84 = var3[var86];
      float var130 = HolyFakeController.pitchTo(var84, var122);
      float var131 = var128 + var130;
      float var258 = 0.5F;
      float var132 = var131 * var258;
      float var133 = 0.2F;
      var88 = 3;
      double var259 = var3[var88];
      byte var90 = 0;
      double var395 = var3[var90];
      double var260 = var259 - var395;
      double var396 = 0.5;
      double var261 = var260 * var396;
      double var262 = Math.atan2(var261, var122);
      double var263 = Math.toDegrees(var262);
      float var264 = (float)var263;
      float var134 = Math.max(var133, var264);
      float var135 = 0.2F;
      float var265 = var130 - var128;
      float var397 = 0.5F;
      float var266 = var265 * var397;
      float var136 = Math.max(var135, var266);
      float var137 = vmHelper_15(this, var126, var132);
      double var92 = HolyFakeController.distance(var3);
      double var94 = 1.0;
      var92 += var94;
      double var490 = Math.max(var6, var92);
      boolean var138 = HolyFakeController.rayHits(var3, var1, var2, var490);
      int var267 = this.flag1 ? 1 : 0;
      var267 |= var138 ? 1 : 0;
      this.flag1 = var267 != 0;
      var267 = (byte)20;
      byte var139;
      if (var5 >= var267) {
         var139 = 1;
      } else {
         var139 = 0;
      }

      label154: {
         var267 = this.intVal4;
         if (var5 > var267) {
            boolean var140 = this.flag1;
            if (var140) {
               var141 = 0;
               break label154;
            }
         }

         var141 = 1;
      }

      float var44;
      float var46;
      label149: {
         float var271 = this.floatVal5;
         Random var398 = this.field1;
         double var399 = var398.nextGaussian();
         float var400 = (float)var399;
         float var491 = 0.01F;
         float var401 = var400 * var491;
         float var272 = var271 + var401;
         float var402 = 0.75F;
         float var492 = 1.35F;
         float var273 = vmHelper_5(var272, var402, var492);
         this.floatVal5 = var273;
         float[] var274 = this.field3;
         FunTimeProfile var403 = this.field2;
         float var404 = var403.floatVal1;
         float var142 = vmHelper_7(this, var274, var404);
         float var275 = this.floatVal3;
         FunTimeProfile var405 = this.field2;
         float var406 = var405.floatVal1;
         float var276 = var275 * var406;
         FunTimeProfile var407 = this.field2;
         float var408 = var407.floatVal3;
         float var277 = var276 * var408;
         var143 = var142 + var277;
         float[] var278 = this.field4;
         FunTimeProfile var409 = this.field2;
         float var410 = var409.floatVal2;
         float var144 = vmHelper_7(this, var278, var410);
         float var279 = this.floatVal4;
         FunTimeProfile var411 = this.field2;
         float var412 = var411.floatVal2;
         float var280 = var279 * var412;
         FunTimeProfile var413 = this.field2;
         float var414 = var413.floatVal3;
         float var281 = var280 * var414;
         var145 = var144 + var281;
         vmHelper_13(this, (var141 != 0));
         float var282 = this.floatVal12;
         float var283 = var282 * var134;
         float var146 = var143 + var283;
         var44 = var146;
         float var284 = 0.5F;
         FunTimeProfile var415 = this.field2;
         float var416 = var415.floatVal26;
         float var285 = var284 - var416;
         float var417 = 2.0F;
         float var286 = var285 * var417;
         float var418 = this.floatVal13;
         float var287 = var286 + var418;
         float var288 = var287 * var136;
         float var147 = var145 + var288;
         var46 = var147;
         MissDirection var148 = this.field13;
         MissDirection var289 = MissDirection.NONE;
         if (var148 != var289 && var141 != 0) {
            boolean var149 = this.flag1;
            if (var149) {
               var150 = 1;
               break label149;
            }
         }

         var150 = 0;
      }

      if (var150 != 0) {
         MissDirection var151 = this.field13;
         int var152 = var151.ordinal();
         switch (var152) {
            case 1:
               double var155 = 0.3;
               double var294 = Math.abs(var84);
               var90 = 3;
               double var423 = var3[var90];
               byte var523 = 0;
               double var498 = var3[var523];
               double var424 = var423 - var498;
               double var499 = 0.5;
               double var425 = var424 * var499;
               double var295 = var294 - var425;
               double var426 = 0.0;
               double var296 = Math.max(var295, var426);
               double var427 = Math.abs(var120);
               byte var524 = 5;
               double var500 = var3[var524];
               byte var536 = 2;
               var92 = var3[var536];
               double var501 = var500 - var92;
               var92 = 0.5;
               double var502 = var501 * var92;
               double var428 = var427 - var502;
               double var503 = 0.0;
               double var429 = Math.max(var428, var503);
               double var297 = Math.hypot(var296, var429);
               var84 = Math.max(var155, var297);
               double var157 = 0.25;
               double var430 = 0.25;
               double var298 = var84 - var430;
               float var431 = this.floatVal22;
               double var432 = var431;
               double var504 = 0.55;
               double var433 = var432 * var504;
               double var299 = var298 - var433;
               var84 = Math.max(var157, var299);
               float var300 = this.floatVal12;
               float var301 = var300 * var134;
               float var434 = 0.5F;
               float var302 = var301 * var434;
               float var159 = var143 + var302;
               var44 = var159;
               var88 = 1;
               double var303 = var3[var88];
               float var304 = HolyFakeController.pitchTo(var303, var84);
               float var160 = var145 + var304;
               float var161 = var160 - var132;
               var46 = var161;
               break;
            case 2:
               float var291 = this.floatVal21;
               float var292 = var291 * var134;
               float var421 = 1.3F;
               float var495 = this.floatVal22;
               float var522 = 0.8F;
               float var496 = var495 * var522;
               float var422 = var421 + var496;
               float var293 = var292 * var422;
               float var154 = var143 + var293;
               var44 = var154;
               break;
            case 3:
               float var419 = 1.15F;
               float var493 = this.floatVal22;
               float var521 = 0.5F;
               float var494 = var493 * var521;
               float var420 = var419 + var494;
               float var290 = var136 * var420;
               float var153 = var145 - var290;
               var46 = var153;
         }
      }

      float var162 = var44 - var1;
      float var163 = HolyFakeController.wrap(var162);
      float var305 = -90.0F;
      float var436 = 90.0F;
      float var164 = vmHelper_5(var46, var305, var436);
      float var165 = var164 - var2;
      float var112 = var163;
      float var56 = var165;
      byte var166 = 0;
      int var58 = var166;

      while (true) {
         int var306 = 3;
         if (var58 >= var306) {
            float var171;
            if (var150 != 0) {
               var171 = 0.15F;
            } else if (var141 != 0) {
               FunTimeProfile var172 = this.field2;
               var171 = var172.floatVal15;
            } else {
               FunTimeProfile var173 = this.field2;
               var171 = var173.floatVal14;
            }

            FunTimeProfile var441 = this.field2;
            float var442 = var441.floatVal16;
            float var313 = var136 * var442;
            float var443;
            if (var150 != 0) {
               var443 = 0.15F;
            } else if (var141 != 0) {
               var443 = 0.5F;
            } else {
               var443 = 0.8F;
            }

            float var314 = var313 * var443;
            float var174 = vmHelper_8(var56, var314);
            float var175 = var112 / var134;
            float var505 = 1.5F;
            float var444 = var136 * var505;
            float var315 = var174 / var444;
            float var176 = vmHelper_6(var175, var315);
            float var177 = var176 - var171;
            float var179;
            if (var141 != 0) {
               FunTimeProfile var178 = this.field2;
               var179 = var178.floatVal8;
            } else {
               FunTimeProfile var180 = this.field2;
               var179 = var180.floatVal7;
            }

            float var316 = this.floatVal5;
            float var181 = var179 / var316;
            float var317 = 0.0F;
            float var538;
            int var182 = (var538 = var177 - var317) == 0.0F ? 0 : (var538 < 0.0F ? -1 : 1);
            float var184;
            if (var182 > 0) {
               float var183 = var181 * var177;
               float var318 = var177 + var171;
               var184 = var183 / var318;
            } else {
               var184 = 0.0F;
            }

            FunTimeProfile var185 = this.field2;
            float var186 = var185.floatVal5;
            float var319 = this.floatVal3;
            float var187 = var186 * var319;
            float var320 = var184 * var112;
            float var188 = var187 + var320;
            FunTimeProfile var189 = this.field2;
            float var190 = var189.floatVal6;
            float var321 = this.floatVal4;
            float var191 = var190 * var321;
            float var323;
            if (var141 != 0) {
               FunTimeProfile var322 = this.field2;
               var323 = var322.floatVal10;
            } else {
               FunTimeProfile var324 = this.field2;
               var323 = var324.floatVal9;
            }

            float var445 = this.floatVal5;
            float var325 = var323 / var445;
            float var326 = var325 * var174;
            float var192 = var191 + var326;
            float var193 = 1.0F;
            FunTimeProfile var327 = this.field2;
            float var328 = var327.floatVal20;
            FunTimeProfile var446 = this.field2;
            float var447 = var446.floatVal20;
            float var329 = var328 * var447;
            float var194 = var193 - var329;
            var84 = var194;
            var84 = Math.sqrt(var84);
            float var197 = (float)var84;
            FunTimeProfile var198 = this.field2;
            float var199 = var198.floatVal18;
            float var330 = Math.abs(var188);
            float var200 = var199 * var330;
            FunTimeProfile var331 = this.field2;
            float var332 = var331.floatVal19;
            float var201 = var200 + var332;
            FunTimeProfile var202 = this.field2;
            float var203 = var202.floatVal18;
            float var333 = Math.abs(var192);
            float var204 = var203 * var333;
            FunTimeProfile var334 = this.field2;
            float var335 = var334.floatVal19;
            FunTimeProfile var448 = this.field2;
            float var449 = var448.floatVal21;
            float var336 = var335 * var449;
            float var205 = var204 + var336;
            float var337 = this.floatVal10;
            FunTimeProfile var450 = this.field2;
            float var451 = var450.floatVal20;
            float var338 = var337 * var451;
            Random var452 = this.field1;
            double var453 = var452.nextGaussian();
            float var454 = (float)var453;
            float var455 = var454 * var201;
            float var456 = var455 * var197;
            float var339 = var338 + var456;
            this.floatVal10 = var339;
            float var340 = this.floatVal11;
            FunTimeProfile var457 = this.field2;
            float var458 = var457.floatVal20;
            float var341 = var340 * var458;
            Random var459 = this.field1;
            double var460 = var459.nextGaussian();
            float var461 = (float)var460;
            float var462 = var461 * var205;
            float var463 = var462 * var197;
            float var342 = var341 + var463;
            this.floatVal11 = var342;
            float var343 = this.floatVal10;
            float var206 = var188 + var343;
            float var344 = this.floatVal11;
            float var207 = var192 + var344;
            float var345 = this.floatVal14;
            float var464 = 1.0F;
            float var346 = var345 + var464;
            this.floatVal14 = var346;
            int var208 = this.intVal2;
            if (var208 == 0) {
               int var209 = this.intVal3;
               if (var209 == 0) {
                  float var347 = 0.0F;
                  float var539;
                  int var210 = (var539 = var177 - var347) == 0.0F ? 0 : (var539 < 0.0F ? -1 : 1);
                  if (var210 > 0) {
                     float var211 = this.floatVal14;
                     float var348 = this.floatVal15;
                     float var540;
                     int var212 = (var540 = var211 - var348) == 0.0F ? 0 : (var540 < 0.0F ? -1 : 1);
                     if (var212 >= 0) {
                        float var214;
                        if (var141 != 0) {
                           FunTimeProfile var213 = this.field2;
                           var214 = var213.floatVal13;
                        } else {
                           FunTimeProfile var215 = this.field2;
                           var214 = var215.floatVal12;
                        }

                        float var349 = this.floatVal5;
                        float var216 = var214 / var349;
                        Random var217 = this.field1;
                        float var218 = var217.nextFloat();
                        float var350 = 1.0F;
                        float var465 = -var216;
                        float var466 = var465 * var177;
                        double var467 = var466;
                        double var468 = Math.exp(var467);
                        float var469 = (float)var468;
                        float var351 = var350 - var469;
                        float var541;
                        int var219 = (var541 = var218 - var351) == 0.0F ? 0 : (var541 < 0.0F ? -1 : 1);
                        if (var219 < 0) {
                           float var470;
                           if (var150 != 0) {
                              var470 = var56;
                           } else {
                              FunTimeProfile var506 = this.field2;
                              float var507 = var506.floatVal11;
                              var470 = var174 * var507;
                           }

                           int var537;
                           if (var141 != 0) {
                              var537 = var5;
                           } else {
                              var537 = 20;
                           }

                           vmHelper_18(this, var112, var470, var134, var136, var537);
                        }
                     }
                  }
               }
            }

            FunTimeProfile var220 = this.field2;
            float var221 = var220.floatVal17;
            float var352 = this.floatVal5;
            double var353 = var352;
            double var354 = Math.sqrt(var353);
            float var355 = (float)var354;
            float var222 = var221 / var355;
            float var356 = this.floatVal6;
            float var527 = this.floatVal6;
            float var508 = var206 - var527;
            float var471 = var222 * var508;
            float var357 = var356 + var471;
            this.floatVal6 = var357;
            float var358 = this.floatVal7;
            float var528 = this.floatVal7;
            float var509 = var207 - var528;
            float var472 = var222 * var509;
            float var359 = var358 + var472;
            this.floatVal7 = var359;
            float var360 = this.floatVal8;
            float var510 = this.floatVal6;
            float var529 = this.floatVal8;
            float var511 = var510 - var529;
            float var473 = var222 * var511;
            float var361 = var360 + var473;
            this.floatVal8 = var361;
            float var362 = this.floatVal9;
            float var512 = this.floatVal7;
            float var530 = this.floatVal9;
            float var513 = var512 - var530;
            float var474 = var222 * var513;
            float var363 = var362 + var474;
            this.floatVal9 = var363;
            float[] var223 = this.field5;
            var306 = (byte)0;
            float var475 = this.floatVal8;
            var223[var306] = var475;
            float[] var224 = this.field5;
            var306 = (byte)1;
            float var476 = this.floatVal9;
            var224[var306] = var476;
            boolean var225 = vmHelper_17(this);
            int var226 = this.intVal3;
            if (var226 > 0) {
               var306 = this.intVal3;
               var88 = 1;
               var306 -= var88;
               this.intVal3 = var306;
               float[] var227 = this.field5;
               byte var368 = 0;
               float[] var478 = this.field5;
               var90 = 1;
               float var531 = 0.0F;
               var478[var90] = var531;
               var227[var368] = var531;
               float var532 = 0.0F;
               this.floatVal9 = var532;
               this.floatVal8 = var532;
               this.floatVal7 = var532;
               this.floatVal6 = var532;
            } else {
               int var228 = this.intVal2;
               if (var228 > 0) {
                  var306 = this.intVal2;
                  var88 = 1;
                  var306 -= var88;
                  this.intVal2 = var306;
                  float[] var229 = this.field5;
                  byte var371 = 0;
                  float[] var480 = this.field5;
                  var90 = 1;
                  float var533 = 0.0F;
                  var480[var90] = var533;
                  var229[var371] = var533;
                  float var372 = this.floatVal6;
                  float var481 = 0.3F;
                  float var373 = var372 * var481;
                  this.floatVal6 = var373;
                  float var374 = this.floatVal7;
                  float var482 = 0.3F;
                  float var375 = var374 * var482;
                  this.floatVal7 = var375;
                  float var376 = this.floatVal8;
                  float var483 = 0.3F;
                  float var377 = var376 * var483;
                  this.floatVal8 = var377;
                  float var378 = this.floatVal9;
                  float var484 = 0.3F;
                  float var379 = var378 * var484;
                  this.floatVal9 = var379;
               } else if (!var225 && var150 == 0 && (var141 == 0 || var138)) {
                  float var231;
                  if (var139 != 0) {
                     FunTimeProfile var230 = this.field2;
                     var231 = var230.floatVal34;
                  } else {
                     FunTimeProfile var232 = this.field2;
                     var231 = var232.floatVal33;
                  }

                  Random var233 = this.field1;
                  float var234 = var233.nextFloat();
                  float var542;
                  int var235 = (var542 = var234 - var231) == 0.0F ? 0 : (var542 < 0.0F ? -1 : 1);
                  if (var235 < 0) {
                     Random var380 = this.field1;
                     FunTimeProfile var485 = this.field2;
                     float var486 = var485.floatVal35;
                     FunTimeProfile var516 = this.field2;
                     float var517 = var516.floatVal36;
                     float var381 = range(var380, var486, var517);
                     var306 = Math.round(var381);
                     this.intVal2 = var306;
                  }
               }
            }

            if (!var225) {
               float[] var236 = this.field5;
               byte var383 = 0;
               float var237 = var236[var383];
               float[] var384 = this.field5;
               var88 = 1;
               float var385 = var384[var88];
               float var238 = vmHelper_6(var237, var385);
               FunTimeProfile var386 = this.field2;
               float var387 = var386.floatVal37;
               float var543;
               int var239 = (var543 = var238 - var387) == 0.0F ? 0 : (var543 < 0.0F ? -1 : 1);
               if (var239 < 0) {
                  float[] var240 = this.field5;
                  var383 = 0;
                  float[] var488 = this.field5;
                  var90 = 1;
                  float var534 = 0.0F;
                  var488[var90] = var534;
                  var240[var383] = var534;
               }
            }

            float[] var389 = this.field5;
            vmHelper_12(this, var389);
            if (var5 <= 0) {
               if (var150 != 0) {
                  vmHelper_2(this, var1, var2, var3, var4, var6, var44, var46);
               } else {
                  vmHelper_9(this, var1, var2, var3, var4, var6, var137, var132, var134, var136, var44, var46);
               }
            }

            label124: {
               float[] var241 = this.field5;
               byte var390 = 0;
               float var242 = var241[var390];
               boolean var243 = Float.isFinite(var242);
               if (var243) {
                  float[] var244 = this.field5;
                  var390 = 1;
                  float var245 = var244[var390];
                  boolean var246 = Float.isFinite(var245);
                  if (var246) {
                     break label124;
                  }
               }

               float[] var247 = this.field5;
               var390 = 0;
               float[] var489 = this.field5;
               var90 = 1;
               float var535 = 0.0F;
               var489[var90] = var535;
               var247[var390] = var535;
            }

            Object var248 = vmHelper_3(this, var1, var2, var4);
            return (float[])var248;
         }

         boolean[] var167 = this.field12;
         boolean var168 = var167[var58];
         if (var168) {
            float[] var307 = this.field6;
            float var308 = var307[var58];
            float[] var437 = this.field10;
            float var438 = var437[var58];
            float var309 = var308 - var438;
            float var169 = var112 - var309;
            var112 = var169;
            float[] var310 = this.field7;
            float var311 = var310[var58];
            float[] var439 = this.field11;
            float var440 = var439[var58];
            float var312 = var311 - var440;
            float var170 = var56 - var312;
            var56 = var170;
         }

         var58++;
      }
   }

   public static float minimumJerk(float var0) {
      float var1 = var0 * var0;
      var1 *= var0;
      float var3 = 10.0F;
      float var7 = -15.0F;
      float var9 = 6.0F;
      var9 *= var0;
      var7 += var9;
      float var5 = var0 * var7;
      var3 += var5;
      return var1 * var3;
   }

   public static float range(Random var0, float var1, float var2) {
      float var5 = var0.nextFloat();
      float var7 = var2 - var1;
      var5 *= var7;
      return var1 + var5;
   }

   public void method_4714(Random var1) {
      byte var4 = 8;
      float[] var9 = new float[var4];
      this.field3 = var9;
      var4 = 8;
      float[] var11 = new float[var4];
      this.field4 = var11;
      var4 = 2;
      float[] var13 = new float[var4];
      this.field5 = var13;
      float var14 = 1.0F;
      this.floatVal5 = var14;
      var4 = 3;
      float[] var16 = new float[var4];
      this.field6 = var16;
      var4 = 3;
      float[] var18 = new float[var4];
      this.field7 = var18;
      var4 = 3;
      float[] var20 = new float[var4];
      this.field8 = var20;
      var4 = 3;
      float[] var22 = new float[var4];
      this.field9 = var22;
      var4 = 3;
      float[] var24 = new float[var4];
      this.field10 = var24;
      var4 = 3;
      float[] var26 = new float[var4];
      this.field11 = var26;
      var4 = 3;
      boolean[] var28 = new boolean[var4];
      this.field12 = var28;
      MissDirection var29 = MissDirection.NONE;
      this.field13 = var29;
      var4 = 1;
      this.flag2 = (var4 != 0);
      this.field1 = var1;
      FunTimeProfile var31 = new FunTimeProfile(var1);
      this.field2 = var31;
   }

   public static void vmHelper_1(Object var0) {
      FunTimeProfile var5 = ((FunTimeOne)var0).field2;
      float var16 = var5.floatVal38;
      Random var7 = ((FunTimeOne)var0).field1;
      double var31 = var7.nextGaussian();
      float var32 = (float)var31;
      float var9 = 0.8F;
      float var33 = var32 * var9;
      float var17 = var16 + var33;
      float var34 = 2.0F;
      var9 = 7.0F;
      float var18 = vmHelper_5(var17, var34, var9);
      int var19 = Math.round(var18);
      ((FunTimeOne)var0).intVal4 = var19;
      int var3 = ((FunTimeOne)var0).flag2 ? 1 : 0;
      label26:
      if (var3 != 0) {
         var3 = ((FunTimeOne)var0).flag3 ? 1 : 0;
         if (var3 == 0) {
            Random var11 = ((FunTimeOne)var0).field1;
            float var12 = var11.nextFloat();
            float var20 = 0.05F;
            float var38;
            var3 = (var38 = var12 - var20) == 0.0F ? 0 : (var38 < 0.0F ? -1 : 1);
            if (var3 >= 0) {
               break label26;
            }
         }

         byte var21 = 0;
         ((FunTimeOne)var0).flag3 = (var21 != 0);
         Random var14 = ((FunTimeOne)var0).field1;
         float var15 = var14.nextFloat();
         float var35 = 0.55F;
         float var39;
         int var22 = (var39 = var15 - var35) == 0.0F ? 0 : (var39 < 0.0F ? -1 : 1);
         MissDirection var23;
         if (var22 < 0) {
            var23 = MissDirection.FLOOR;
         } else {
            float var36 = 0.85F;
            float var40;
            int var24 = (var40 = var15 - var36) == 0.0F ? 0 : (var40 < 0.0F ? -1 : 1);
            if (var24 < 0) {
               var23 = MissDirection.SIDE;
            } else {
               var23 = MissDirection.HIGH;
            }
         }

         ((FunTimeOne)var0).field13 = var23;
         Random var25 = ((FunTimeOne)var0).field1;
         boolean var26 = var25.nextBoolean();
         float var27;
         if (var26) {
            var27 = 1.0F;
         } else {
            var27 = -1.0F;
         }

         ((FunTimeOne)var0).floatVal21 = var27;
         Random var28 = ((FunTimeOne)var0).field1;
         float var29 = var28.nextFloat();
         ((FunTimeOne)var0).floatVal22 = var29;
         return;
      }

      MissDirection var30 = MissDirection.NONE;
      ((FunTimeOne)var0).field13 = var30;
   }

   public static void vmHelper_2(Object var0, float var1, float var2, Object var3, float var4, double var5, float var7, float var8) {
      float[] var17 = ((FunTimeOne)var0).field5;
      byte var19 = 0;
      float var32 = var17[var19];
      float[] var34 = ((FunTimeOne)var0).field5;
      byte var21 = 1;
      float var35 = var34[var21];
      Object var11 = vmHelper_16(var0, var1, var2, var32, var35, var4);
      byte var15 = 0;
      float var13 = ((float[])var11)[var15];
      byte var33 = 1;
      float var31 = ((float[])var11)[var33];
      boolean var30 = HolyFakeController.rayHits((double[])var3, var13, var31, var5);
      if (var30) {
         float var23 = var7 - var1;
         var23 = HolyFakeController.wrap(var23);
         float var27 = -90.0F;
         float var29 = 90.0F;
         float var25 = vmHelper_5(var8, var27, var29);
         var25 -= var2;
         byte var38 = 0;
         vmHelper_10(var0, var1, var2, var3, var4, var5, var23, var25, var11, (var38 != 0));
      }
   }

   public static Object vmHelper_3(Object var0, float var1, float var2, float var3) {
      float var4;
      float var6;
      label28: {
         float var12 = 0.0F;
         var4 = var12;
         var12 = 0.0F;
         var6 = var12;
         float[] var25 = ((FunTimeOne)var0).field5;
         int var14 = 0;
         var12 = var25[var14];
         float var56 = 0.0F;
         float var105;
         int var27 = (var105 = var12 - var56) == 0.0F ? 0 : (var105 < 0.0F ? -1 : 1);
         if (var27 == 0) {
            float[] var28 = ((FunTimeOne)var0).field5;
            var14 = (byte)1;
            var12 = var28[var14];
            float var58 = 0.0F;
            float var106;
            int var30 = (var106 = var12 - var58) == 0.0F ? 0 : (var106 < 0.0F ? -1 : 1);
            if (var30 == 0) {
               float var99 = 0.0F;
               ((FunTimeOne)var0).floatVal20 = var99;
               ((FunTimeOne)var0).floatVal19 = var99;
               break label28;
            }
         }

         float[] var31 = ((FunTimeOne)var0).field5;
         var14 = (byte)0;
         var12 = var31[var14];
         float var60 = ((FunTimeOne)var0).floatVal19;
         var12 += var60;
         float[] var34 = ((FunTimeOne)var0).field5;
         var14 = (byte)1;
         float var35 = var34[var14];
         float var62 = ((FunTimeOne)var0).floatVal20;
         float var36 = var35 + var62;
         var12 = HolyFakeController.quantize(var12, var3);
         var4 = var12;
         var12 = HolyFakeController.quantize(var36, var3);
         var6 = var12;
         float var16 = 0.0F;
         float var107;
         var14 = (var107 = var3 - var16) == 0.0F ? 0 : (var107 < 0.0F ? -1 : 1);
         float var65;
         if (var14 > 0) {
            float var64 = var12 - var12;
            var16 = -var3;
            var65 = vmHelper_5(var64, var16, var3);
         } else {
            var65 = 0.0F;
         }

         ((FunTimeOne)var0).floatVal19 = var65;
         var16 = 0.0F;
         float var108;
         var14 = (var108 = var3 - var16) == 0.0F ? 0 : (var108 < 0.0F ? -1 : 1);
         float var68;
         if (var14 > 0) {
            float var67 = var36 - var12;
            var16 = -var3;
            var68 = vmHelper_5(var67, var16, var3);
         } else {
            var68 = 0.0F;
         }

         ((FunTimeOne)var0).floatVal20 = var68;
         float var69 = 0.0F;
         float var109;
         int var39 = (var109 = var3 - var69) == 0.0F ? 0 : (var109 < 0.0F ? -1 : 1);
         if (var39 > 0) {
            var12 = vmHelper_6(var12, var12);
            var16 = ((FunTimeOne)var0).floatVal16;
            float var18 = ((FunTimeOne)var0).floatVal17;
            var16 = vmHelper_6(var16, var18);
            float var70 = vmHelper_11(var0, var16);
            float var110;
            int var41 = (var110 = var12 - var70) == 0.0F ? 0 : (var110 < 0.0F ? -1 : 1);
            if (var41 < 0) {
               float[] var42 = ((FunTimeOne)var0).field5;
               byte var71 = 0;
               var12 = var42[var71];
               var12 = Math.signum(var12);
               float[] var72 = ((FunTimeOne)var0).field5;
               byte var96 = 0;
               float var73 = var72[var96];
               float var74 = Math.abs(var73);
               float var75 = var74 / var3;
               double var76 = var75;
               double var77 = Math.ceil(var76);
               float var78 = (float)var77;
               var12 *= var78;
               var12 *= var3;
               var4 = var12;
               float[] var47 = ((FunTimeOne)var0).field5;
               var71 = 1;
               var12 = var47[var71];
               var12 = Math.signum(var12);
               float[] var80 = ((FunTimeOne)var0).field5;
               byte var97 = 1;
               float var81 = var80[var97];
               float var82 = Math.abs(var81);
               float var83 = var82 / var3;
               double var84 = var83;
               double var85 = Math.ceil(var84);
               float var86 = (float)var85;
               var12 *= var86;
               var12 *= var3;
               var6 = var12;
               var16 = 0.0F;
               ((FunTimeOne)var0).floatVal20 = var16;
               ((FunTimeOne)var0).floatVal19 = var16;
            }
         }
      }

      float var52 = var2 + var6;
      float var87 = -90.0F;
      float var100 = 90.0F;
      var52 = vmHelper_5(var52, var87, var100);
      var87 = ((FunTimeOne)var0).floatVal16;
      var100 = ((FunTimeOne)var0).floatVal17;
      var87 = vmHelper_6(var87, var100);
      ((FunTimeOne)var0).floatVal18 = var87;
      ((FunTimeOne)var0).floatVal16 = var4;
      var87 = var52 - var2;
      ((FunTimeOne)var0).floatVal17 = var87;
      byte var54 = 2;
      float[] var55 = new float[var54];
      byte var102 = 0;
      float var104 = var1 + var4;
      var55[var102] = var104;
      byte var103 = 1;
      var55[var103] = var52;
      return var55;
   }

   public static int vmHelper_4(Object var0) {
      Random var5 = ((FunTimeOne)var0).field1;
      float var10 = var5.nextFloat();
      float var1 = var10;
      byte var11 = 0;
      int var3 = var11;

      while (true) {
         float[] var7 = HolyFakeController.CONST19;
         int var14 = Array.getLength(var7);
         if (var3 >= var14) {
            float[] var13 = HolyFakeController.CONST19;
            return Array.getLength(var13);
         }

         var7 = HolyFakeController.CONST19;
         float var16 = var7[var3];
         float var18;
         int var12 = (var18 = var1 - var16) == 0.0F ? 0 : (var18 < 0.0F ? -1 : 1);
         if (var12 <= 0) {
            byte var17 = 1;
            return var3 + var17;
         }

         var3++;
      }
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

   public static float vmHelper_6(float var0, float var1) {
      float var2 = var0 * var0;
      float var4 = var1 * var1;
      var2 += var4;
      double var8 = var2;
      double var9 = Math.sqrt(var8);
      return (float)var9;
   }

   public static float vmHelper_7(Object var0, Object var1, float var2) {
      int var11 = ((FunTimeOne)var0).intVal1;
      int var13 = 1;
      var11 -= var13;
      float var23 = var11;
      float var9 = Math.min(var2, var23);
      float var24 = 0.0F;
      float var34;
      int var16 = (var34 = var9 - var24) == 0.0F ? 0 : (var34 < 0.0F ? -1 : 1);
      if (var16 <= 0) {
         byte var31 = 0;
         return ((float[])var1)[var31];
      } else {
         int var17 = (int)var9;
         float var25 = var17;
         var9 -= var25;
         int var26 = 1;
         int var19 = var17 + var26;
         var26 = ((FunTimeOne)var0).intVal1;
         if (var19 >= var26) {
            var9 = ((float[])var1)[var17];
         } else {
            float var21 = ((float[])var1)[var17];
            byte var15 = 1;
            var13 = var17 + var15;
            float var28 = ((float[])var1)[var13];
            float var33 = ((float[])var1)[var17];
            float var29 = var28 - var33;
            float var30 = var29 * var9;
            var9 = var21 + var30;
         }

         return var9;
      }
   }

   public static float vmHelper_8(float var0, float var1) {
      float var2 = Math.signum(var0);
      float var4 = 0.0F;
      float var6 = Math.abs(var0);
      var6 -= var1;
      var4 = Math.max(var4, var6);
      return var2 * var4;
   }

   public static void vmHelper_9(
      Object var0, float var1, float var2, Object var3, float var4, double var5, float var7, float var8, float var9, float var10, float var11, float var12
   ) {
      float[] var31 = ((FunTimeOne)var0).field5;
      byte var33 = 0;
      float var73 = var31[var33];
      float[] var81 = ((FunTimeOne)var0).field5;
      byte var35 = 1;
      float var82 = var81[var35];
      Object var25 = vmHelper_16(var0, var1, var2, var73, var82, var4);
      byte var29 = 0;
      float var27 = ((float[])var25)[var29];
      byte var74 = 1;
      float var65 = ((float[])var25)[var74];
      boolean var44 = HolyFakeController.rayHits((double[])var3, var27, var65, var5);
      if (!var44) {
         var29 = 0;
         var27 = ((float[])var25)[var29];
         var27 -= var7;
         var27 = HolyFakeController.wrap(var27);
         float var67 = -var9;
         float var75 = 0.55F;
         float var68 = var67 * var75;
         float var83 = 0.55F;
         float var76 = var9 * var83;
         var27 = vmHelper_5(var27, var68, var76);
         float var45 = var7 + var27;
         byte var56 = 1;
         float var46 = ((float[])var25)[var56];
         float var77 = 0.55F;
         float var69 = var10 * var77;
         var27 = var8 - var69;
         float var84 = 0.55F;
         float var78 = var10 * var84;
         float var70 = var8 + var78;
         float var47 = vmHelper_5(var46, var27, var70);
         Random var48 = ((FunTimeOne)var0).field1;
         var27 = 0.0F;
         float var71 = 0.6F;
         float var49 = range(var48, var27, var71);
         var27 = var11 - var45;
         var27 = HolyFakeController.wrap(var27);
         var27 *= var49;
         float var50 = var45 + var27;
         float var85 = 0.55F;
         float var79 = var10 * var85;
         float var72 = var8 - var79;
         float var87 = 0.55F;
         float var86 = var10 * var87;
         float var80 = var8 + var86;
         var27 = vmHelper_5(var12, var72, var80);
         var27 -= var47;
         var27 *= var49;
         float var51 = var47 + var27;
         float var37 = var50 - var1;
         var37 = HolyFakeController.wrap(var37);
         float var39 = var51 - var2;
         byte var43 = 1;
         vmHelper_10(var0, var1, var2, var3, var4, var5, var37, var39, var25, (var43 != 0));
      }
   }

   public static void vmHelper_10(Object var0, float var1, float var2, Object var3, float var4, double var5, float var7, float var8, Object var9, boolean var10) {
      int var27 = 2;
      float[] var40 = new float[var27];
      byte var31 = 0;
      var40[var31] = var7;
      var31 = 1;
      var40[var31] = var8;
      byte var29 = 0;
      float var41 = var40[var29];
      float[] var56 = ((FunTimeOne)var0).field5;
      var31 = 0;
      float var57 = var56[var31];
      float var42 = var41 - var57;
      var29 = 1;
      float var43 = var40[var29];
      float[] var59 = ((FunTimeOne)var0).field5;
      var31 = 1;
      float var60 = var59[var31];
      float var44 = var43 - var60;
      float var45 = vmHelper_6(var42, var44);
      float var46 = 2.5F;
      float var61 = 0.3F;
      float[] var73 = ((FunTimeOne)var0).field5;
      byte var33 = 0;
      float var74 = var73[var33];
      float[] var95 = ((FunTimeOne)var0).field5;
      byte var35 = 1;
      float var96 = var95[var35];
      float var75 = vmHelper_6(var74, var96);
      float var62 = var61 * var75;
      float var47 = var46 + var62;
      float var115;
      var27 = (var115 = var45 - var47) == 0.0F ? 0 : (var115 < 0.0F ? -1 : 1);
      if (var27 > 0) {
         var29 = 0;
         float[] var76 = ((FunTimeOne)var0).field5;
         var33 = 0;
         float var77 = var76[var33];
         float var98 = var42 * var47;
         float var99 = var98 / var45;
         float var78 = var77 + var99;
         var40[var29] = var78;
         var29 = 1;
         float[] var79 = ((FunTimeOne)var0).field5;
         var33 = 1;
         float var80 = var79[var33];
         float var101 = var44 * var47;
         float var102 = var101 / var45;
         float var81 = var80 + var102;
         var40[var29] = var81;
      }

      vmHelper_12(var0, var40);
      var35 = 0;
      float var103 = var40[var35];
      byte var37 = 1;
      float var113 = var40[var37];
      Object var49 = vmHelper_16(var0, var1, var2, var103, var113, var4);
      var31 = 0;
      float var65 = ((float[])var49)[var31];
      var33 = 1;
      float var83 = ((float[])var49)[var33];
      int var50 = HolyFakeController.rayHits((double[])var3, var65, var83, var5) ? 1 : 0;
      if (var10) {
         if (var50 == 0) {
            var31 = 0;
            float var66 = ((float[])var49)[var31];
            var33 = 1;
            float var85 = ((float[])var49)[var33];
            float var51 = HolyFakeController.miss((double[])var3, var66, var85);
            var33 = 0;
            float var86 = ((float[])var9)[var33];
            var35 = 1;
            float var107 = ((float[])var9)[var35];
            float var67 = HolyFakeController.miss((double[])var3, var86, var107);
            float var116;
            var50 = (var116 = var51 - var67) == 0.0F ? 0 : (var116 < 0.0F ? -1 : 1);
            if (var50 >= 0) {
               return;
            }
         }
      } else if (var50 != 0) {
         return;
      }

      float[] var53 = ((FunTimeOne)var0).field5;
      var29 = 0;
      var33 = 0;
      float var87 = var40[var33];
      var53[var29] = var87;
      float[] var54 = ((FunTimeOne)var0).field5;
      var29 = 1;
      var33 = 1;
      float var88 = var40[var33];
      var54[var29] = var88;
      float var55 = 0.5F;
      float[] var89 = ((FunTimeOne)var0).field5;
      var33 = 0;
      float var90 = var89[var33];
      float var91 = var90 * var55;
      ((FunTimeOne)var0).floatVal6 = var91;
      ((FunTimeOne)var0).floatVal8 = var91;
      float[] var92 = ((FunTimeOne)var0).field5;
      var33 = 1;
      float var93 = var92[var33];
      float var94 = var93 * var55;
      ((FunTimeOne)var0).floatVal7 = var94;
      ((FunTimeOne)var0).floatVal9 = var94;
      vmHelper_14(var0);
   }

   public static float vmHelper_11(Object var0, float var1) {
      float var4 = 32.0F;
      float var10;
      int var2 = (var10 = var1 - var4) == 0.0F ? 0 : (var10 < 0.0F ? -1 : 1);
      if (var2 >= 0) {
         return 0.38F;
      } else {
         float var5 = ((FunTimeOne)var0).floatVal18;
         var4 = 1.0F;
         float var11;
         var2 = (var11 = var5 - var4) == 0.0F ? 0 : (var11 < 0.0F ? -1 : 1);
         if (var2 <= 0) {
            var4 = 8.0F;
            float var12;
            var2 = (var12 = var1 - var4) == 0.0F ? 0 : (var12 < 0.0F ? -1 : 1);
            if (var2 >= 0) {
               return 1.0F;
            }
         }

         return 0.0F;
      }
   }

   public static void vmHelper_12(Object var0, Object var1) {
      float var18 = ((FunTimeOne)var0).floatVal16;
      float var20 = ((FunTimeOne)var0).floatVal17;
      var18 = vmHelper_6(var18, var20);
      float[] var30 = HolyFakeController.CONST10;
      float var31 = HolyFakeController.envelope(var30, var18);
      var20 = 0.9F;
      float var32 = var31 * var20;
      float var4 = var32;
      var20 = 0.0F;
      float var98;
      int var33 = (var98 = var18 - var20) == 0.0F ? 0 : (var98 < 0.0F ? -1 : 1);
      if (var33 == 0) {
         var18 = ((FunTimeOne)var0).floatVal18;
         var20 = 2.0F;
         float var99;
         int var35 = (var99 = var18 - var20) == 0.0F ? 0 : (var99 < 0.0F ? -1 : 1);
         if (var35 >= 0) {
            var20 = 3.6F;
            var18 = Math.min(var32, var20);
            var4 = var18;
         }
      }

      float[] var37 = HolyFakeController.CONST11;
      var18 = HolyFakeController.envelope(var37, var18);
      var20 = 0.9F;
      var18 *= var20;
      float var6 = var18;
      byte var40 = 0;
      int var8 = var40;

      while (true) {
         byte var61 = 2;
         if (var8 >= var61) {
            byte var72 = 0;
            float var50 = ((float[])var1)[var72];
            byte var86 = 1;
            var20 = ((float[])var1)[var86];
            float var51 = vmHelper_6(var50, var20);
            var18 = vmHelper_11(var0, var18);
            var20 = 1.25F;
            var18 *= var20;
            float var100;
            int var54 = (var100 = var51 - var18) == 0.0F ? 0 : (var100 < 0.0F ? -1 : 1);
            if (var54 < 0) {
               var20 = 0.0F;
               float var101;
               int var55 = (var101 = var18 - var20) == 0.0F ? 0 : (var101 < 0.0F ? -1 : 1);
               if (var55 > 0) {
                  byte var76 = 0;
                  float var87 = ((FunTimeOne)var0).floatVal16;
                  float var88 = var87 / var18;
                  float var89 = var88 * var18;
                  ((float[])var1)[var76] = var89;
                  byte var77 = 1;
                  float var90 = ((FunTimeOne)var0).floatVal17;
                  float var91 = var90 / var18;
                  float var92 = var91 * var18;
                  ((float[])var1)[var77] = var92;
               }
            }

            return;
         }

         byte var62 = 0;
         var18 = ((float[])var1)[var62];
         byte var22 = 1;
         var20 = ((float[])var1)[var22];
         var18 = vmHelper_6(var18, var20);
         float var102;
         int var43 = (var102 = var18 - var4) == 0.0F ? 0 : (var102 < 0.0F ? -1 : 1);
         if (var43 > 0) {
            byte var64 = 0;
            float var78 = ((float[])var1)[var64];
            float var24 = var4 / var18;
            float var79 = var78 * var24;
            ((float[])var1)[var64] = var79;
            byte var65 = 1;
            float var80 = ((float[])var1)[var65];
            var24 = var4 / var18;
            float var81 = var80 * var24;
            ((float[])var1)[var65] = var81;
         }

         byte var66 = 0;
         var18 = ((float[])var1)[var66];
         var20 = ((FunTimeOne)var0).floatVal16;
         var18 -= var20;
         byte var68 = 1;
         float var46 = ((float[])var1)[var68];
         var20 = ((FunTimeOne)var0).floatVal17;
         float var47 = var46 - var20;
         var18 = vmHelper_6(var18, var47);
         float var103;
         int var49 = (var103 = var18 - var6) == 0.0F ? 0 : (var103 < 0.0F ? -1 : 1);
         if (var49 > 0) {
            byte var70 = 0;
            float var82 = ((FunTimeOne)var0).floatVal16;
            float var94 = var18 * var6;
            var94 /= var18;
            float var83 = var82 + var94;
            ((float[])var1)[var70] = var83;
            byte var71 = 1;
            float var84 = ((FunTimeOne)var0).floatVal17;
            var94 = var47 * var6;
            var94 /= var18;
            float var85 = var84 + var94;
            ((float[])var1)[var71] = var85;
         }

         var8++;
      }
   }

   public static void vmHelper_13(Object var0, boolean var1) {
      float var17;
      if (var1) {
         FunTimeProfile var8 = ((FunTimeOne)var0).field2;
         var17 = var8.floatVal25;
      } else {
         var17 = 1.0F;
      }

      var17 = 1.0F;
      FunTimeProfile var10 = ((FunTimeOne)var0).field2;
      float var26 = var10.floatVal24;
      var17 /= var26;
      float var27;
      if (var1) {
         var27 = 2.5F;
      } else {
         var27 = 1.0F;
      }

      float var20 = var17 * var27;
      float var21 = 2.0F;
      float var22 = var21 * var20;
      double var23 = var22;
      double var24 = Math.sqrt(var23);
      float var25 = (float)var24;
      float var28 = ((FunTimeOne)var0).floatVal12;
      float var12 = ((FunTimeOne)var0).floatVal12;
      var12 = -var12;
      var12 *= var20;
      Random var14 = ((FunTimeOne)var0).field1;
      double var45 = var14.nextGaussian();
      float var46 = (float)var45;
      FunTimeProfile var16 = ((FunTimeOne)var0).field2;
      float var58 = var16.floatVal22;
      float var47 = var46 * var58;
      float var48 = var47 * var17;
      float var49 = var48 * var25;
      var12 += var49;
      float var29 = var28 + var12;
      ((FunTimeOne)var0).floatVal12 = var29;
      float var30 = ((FunTimeOne)var0).floatVal13;
      var12 = ((FunTimeOne)var0).floatVal13;
      var12 = -var12;
      var12 *= var20;
      var14 = ((FunTimeOne)var0).field1;
      double var51 = var14.nextGaussian();
      float var52 = (float)var51;
      var16 = ((FunTimeOne)var0).field2;
      float var60 = var16.floatVal23;
      float var53 = var52 * var60;
      float var54 = var53 * var17;
      float var55 = var54 * var25;
      var12 += var55;
      float var31 = var30 + var12;
      ((FunTimeOne)var0).floatVal13 = var31;
      float var32 = ((FunTimeOne)var0).floatVal12;
      var12 = -2.5F;
      float var56 = 2.5F;
      float var33 = vmHelper_5(var32, var12, var56);
      ((FunTimeOne)var0).floatVal12 = var33;
      float var34 = ((FunTimeOne)var0).floatVal13;
      var12 = -1.2F;
      float var57 = 1.2F;
      float var35 = vmHelper_5(var34, var12, var57);
      ((FunTimeOne)var0).floatVal13 = var35;
   }

   public static void vmHelper_14(Object var0) {
      boolean[] var1 = ((FunTimeOne)var0).field12;
      byte var3 = 0;
      Arrays.fill(var1, (var3 != 0));
      float var4 = 99.0F;
      ((FunTimeOne)var0).floatVal14 = var4;
      float var5 = 0.0F;
      ((FunTimeOne)var0).floatVal15 = var5;
   }

   public static float vmHelper_15(Object var0, float var1, float var2) {
      int var7 = ((FunTimeOne)var0).intVal1;
      label18:
      if (var7 > 0) {
         float var9 = ((FunTimeOne)var0).floatVal2;
         float var19 = var1 - var9;
         float var20 = HolyFakeController.wrap(var19);
         float var21 = Math.abs(var20);
         var9 = 45.0F;
         float var89;
         var7 = (var89 = var21 - var9) == 0.0F ? 0 : (var89 < 0.0F ? -1 : 1);
         if (var7 <= 0) {
            float[] var36 = ((FunTimeOne)var0).field4;
            byte var11 = 0;
            var9 = var36[var11];
            float var23 = var2 - var9;
            float var24 = Math.abs(var23);
            var9 = 45.0F;
            float var90;
            var7 = (var90 = var24 - var9) == 0.0F ? 0 : (var90 < 0.0F ? -1 : 1);
            if (var7 <= 0) {
               var9 = ((FunTimeOne)var0).floatVal1;
               var9 += var20;
               ((FunTimeOne)var0).floatVal1 = var9;
               break label18;
            }
         }

         byte var39 = 0;
         ((FunTimeOne)var0).intVal1 = var39;
      }

      var7 = ((FunTimeOne)var0).intVal1;
      if (var7 == 0) {
         ((FunTimeOne)var0).floatVal1 = var1;
         float var57 = 0.0F;
         ((FunTimeOne)var0).floatVal4 = var57;
         ((FunTimeOne)var0).floatVal3 = var57;
      }

      ((FunTimeOne)var0).floatVal2 = var1;
      float[] var27 = ((FunTimeOne)var0).field3;
      int var42 = 0;
      float[] var58 = ((FunTimeOne)var0).field3;
      byte var13 = 1;
      byte var15 = 7;
      System.arraycopy(var27, var42, var58, var13, var15);
      float[] var28 = ((FunTimeOne)var0).field4;
      var42 = (byte)0;
      var58 = ((FunTimeOne)var0).field4;
      var13 = 1;
      var15 = 7;
      System.arraycopy(var28, var42, var58, var13, var15);
      float[] var29 = ((FunTimeOne)var0).field3;
      var42 = (byte)0;
      float var60 = ((FunTimeOne)var0).floatVal1;
      var29[var42] = var60;
      float[] var30 = ((FunTimeOne)var0).field4;
      var42 = (byte)0;
      var30[var42] = var2;
      var42 = ((FunTimeOne)var0).intVal1;
      byte var61 = 1;
      var42 += var61;
      byte var62 = 8;
      var42 = Math.min(var42, var62);
      ((FunTimeOne)var0).intVal1 = var42;
      float[] var49 = ((FunTimeOne)var0).field3;
      FunTimeProfile var63 = ((FunTimeOne)var0).field2;
      float var64 = var63.floatVal1;
      float var31 = vmHelper_7(var0, var49, var64);
      var58 = ((FunTimeOne)var0).field3;
      FunTimeProfile var76 = ((FunTimeOne)var0).field2;
      float var77 = var76.floatVal1;
      float var85 = 1.0F;
      float var78 = var77 + var85;
      float var50 = vmHelper_7(var0, var58, var78);
      float var32 = var31 - var50;
      float[] var51 = ((FunTimeOne)var0).field4;
      FunTimeProfile var66 = ((FunTimeOne)var0).field2;
      float var67 = var66.floatVal2;
      float var33 = vmHelper_7(var0, var51, var67);
      var58 = ((FunTimeOne)var0).field4;
      FunTimeProfile var79 = ((FunTimeOne)var0).field2;
      float var80 = var79.floatVal2;
      float var86 = 1.0F;
      float var81 = var80 + var86;
      float var52 = vmHelper_7(var0, var58, var81);
      float var34 = var33 - var52;
      float var53 = ((FunTimeOne)var0).floatVal3;
      FunTimeProfile var69 = ((FunTimeOne)var0).field2;
      float var70 = var69.floatVal4;
      float var87 = ((FunTimeOne)var0).floatVal3;
      float var82 = var32 - var87;
      float var71 = var70 * var82;
      float var54 = var53 + var71;
      ((FunTimeOne)var0).floatVal3 = var54;
      float var55 = ((FunTimeOne)var0).floatVal4;
      FunTimeProfile var72 = ((FunTimeOne)var0).field2;
      float var73 = var72.floatVal4;
      float var88 = ((FunTimeOne)var0).floatVal4;
      float var83 = var34 - var88;
      float var74 = var73 * var83;
      float var56 = var55 + var74;
      ((FunTimeOne)var0).floatVal4 = var56;
      return ((FunTimeOne)var0).floatVal1;
   }

   public static Object vmHelper_16(Object var0, float var1, float var2, float var3, float var4, float var5) {
      float var8 = 0.0F;
      float var34;
      int var6 = (var34 = var3 - var8) == 0.0F ? 0 : (var34 < 0.0F ? -1 : 1);
      if (var6 == 0) {
         var8 = 0.0F;
         float var35;
         var6 = (var35 = var4 - var8) == 0.0F ? 0 : (var35 < 0.0F ? -1 : 1);
         if (var6 == 0) {
            byte var20 = 2;
            float[] var21 = new float[var20];
            byte var24 = 0;
            var21[var24] = var1;
            var24 = 1;
            var21[var24] = var2;
            return var21;
         }
      }

      byte var18 = 2;
      float[] var19 = new float[var18];
      byte var10 = 0;
      float var16 = ((FunTimeOne)var0).floatVal19;
      float var14 = var3 + var16;
      var14 = HolyFakeController.quantize(var14, var5);
      float var12 = var1 + var14;
      var19[var10] = var12;
      var10 = 1;
      var16 = ((FunTimeOne)var0).floatVal20;
      var14 = var4 + var16;
      var14 = HolyFakeController.quantize(var14, var5);
      var12 = var2 + var14;
      var14 = -90.0F;
      var16 = 90.0F;
      var12 = vmHelper_5(var12, var14, var16);
      var19[var10] = var12;
      return var19;
   }

   public static boolean vmHelper_17(Object var0) {
      byte var13 = 0;
      byte var1 = var13;
      var13 = 0;
      int var3 = var13;

      while (true) {
         byte var15 = 3;
         if (var3 >= var15) {
            return (var1 != 0);
         }

         boolean[] var25 = ((FunTimeOne)var0).field12;
         int var26 = var25[var3] ? 1 : 0;
         if (var26 != 0) {
            var26 = (byte)1;
            var1 = (byte)var26;
            float[] var28 = ((FunTimeOne)var0).field9;
            float var17 = var28[var3];
            float var19 = 1.0F;
            var17 += var19;
            var28[var3] = var17;
            float var29 = 1.0F;
            float[] var47 = ((FunTimeOne)var0).field9;
            float var48 = var47[var3];
            float[] var55 = ((FunTimeOne)var0).field8;
            var17 = var55[var3];
            float var49 = var48 / var17;
            float var30 = Math.min(var29, var49);
            double var31 = var30;
            double var50 = 1.08;
            double var32 = Math.pow(var31, var50);
            float var33 = (float)var32;
            float var34 = minimumJerk(var33);
            float[] var35 = ((FunTimeOne)var0).field6;
            float var36 = var35[var3];
            float var37 = var36 * var34;
            float[] var38 = ((FunTimeOne)var0).field7;
            float var39 = var38[var3];
            float var40 = var39 * var34;
            float[] var41 = ((FunTimeOne)var0).field5;
            var15 = 0;
            var17 = var41[var15];
            float[] var21 = ((FunTimeOne)var0).field10;
            float var64 = var21[var3];
            var19 = var37 - var64;
            var17 += var19;
            var41[var15] = var17;
            float[] var42 = ((FunTimeOne)var0).field5;
            var15 = 1;
            var17 = var42[var15];
            var21 = ((FunTimeOne)var0).field11;
            float var66 = var21[var3];
            var19 = var40 - var66;
            var17 += var19;
            var42[var15] = var17;
            float[] var43 = ((FunTimeOne)var0).field10;
            var43[var3] = var37;
            float[] var44 = ((FunTimeOne)var0).field11;
            var44[var3] = var40;
            float var53 = 1.0F;
            float var67;
            var26 = (var67 = var30 - var53) == 0.0F ? 0 : (var67 < 0.0F ? -1 : 1);
            if (var26 >= 0) {
               boolean[] var46 = ((FunTimeOne)var0).field12;
               byte var61 = 0;
               var46[var3] = (var61 != 0);
            }
         }

         var3++;
      }
   }

   public static void vmHelper_18(Object var0, float var1, float var2, float var3, float var4, int var5) {
      float var30 = vmHelper_6(var1, var2);
      float var32 = 0.05F;
      float var199;
      int var48 = (var199 = var30 - var32) == 0.0F ? 0 : (var199 < 0.0F ? -1 : 1);
      if (var48 >= 0) {
         float var49 = 1.5F;
         var32 = 2.0F;
         float var34 = Math.abs(var1);
         var34 *= var3;
         float var36 = Math.abs(var2);
         var36 *= var4;
         var34 += var36;
         var32 *= var34;
         var32 /= var30;
         float var50 = Math.max(var49, var32);
         var30 /= var50;
         var32 = 1.0F;
         var30 += var32;
         double var53 = var30;
         double var54 = Math.log(var53);
         double var104 = 2.0;
         double var105 = Math.log(var104);
         double var55 = var54 / var105;
         var30 = (float)var55;
         float var57 = ((FunTimeOne)var0).floatVal5;
         FunTimeProfile var106 = ((FunTimeOne)var0).field2;
         var32 = var106.floatVal27;
         FunTimeProfile var156 = ((FunTimeOne)var0).field2;
         var34 = var156.floatVal28;
         var34 *= var30;
         var32 += var34;
         var30 = var57 * var32;
         Random var109 = ((FunTimeOne)var0).field1;
         double var110 = var109.nextGaussian();
         double var159 = 0.15;
         double var111 = var110 * var159;
         double var112 = Math.exp(var111);
         var32 = (float)var112;
         var30 *= var32;
         float var12 = var30;
         if (var5 > 0) {
            byte var114 = 20;
            if (var5 < var114) {
               var32 = 3.5F;
               var34 = var5;
               var32 = Math.max(var32, var34);
               var30 = Math.min(var30, var32);
               var12 = var30;
            }
         }

         var30 = 3.5F;
         var30 = Math.max(var30, var12);
         var32 = 1.0F;
         FunTimeProfile var161 = ((FunTimeOne)var0).field2;
         var34 = var161.floatVal5;
         var32 -= var34;
         var30 *= var32;
         FunTimeProfile var119 = ((FunTimeOne)var0).field2;
         var32 = var119.floatVal3;
         var30 *= var32;
         var32 = ((FunTimeOne)var0).floatVal3;
         var32 *= var30;
         float var65 = var1 + var32;
         var1 = var65;
         var32 = ((FunTimeOne)var0).floatVal4;
         var32 *= var30;
         var30 = var2 + var32;
         var2 = var30;
         Random var67 = ((FunTimeOne)var0).field1;
         var30 = var67.nextFloat();
         FunTimeProfile var125 = ((FunTimeOne)var0).field2;
         var32 = var125.floatVal30;
         float var200;
         int var69 = (var200 = var30 - var32) == 0.0F ? 0 : (var200 < 0.0F ? -1 : 1);
         if (var69 < 0) {
            Random var70 = ((FunTimeOne)var0).field1;
            var32 = 1.03F;
            var34 = 1.15F;
            var30 = range(var70, var32, var34);
         } else {
            FunTimeProfile var72 = ((FunTimeOne)var0).field2;
            var30 = var72.floatVal29;
            Random var128 = ((FunTimeOne)var0).field1;
            double var129 = var128.nextGaussian();
            var32 = (float)var129;
            var34 = 0.06F;
            var32 *= var34;
            var30 += var32;
         }

         Random var74 = ((FunTimeOne)var0).field1;
         double var75 = var74.nextGaussian();
         FunTimeProfile var132 = ((FunTimeOne)var0).field2;
         var32 = var132.floatVal31;
         double var134 = var32;
         double var76 = var75 * var134;
         double var77 = Math.toRadians(var76);
         double var78 = Math.cos(var77);
         var30 = (float)var78;
         double var80 = Math.sin(var77);
         var30 = (float)var80;
         byte var82 = 0;
         int var26 = var82;
         byte var83 = 0;
         int var28 = var83;

         while (true) {
            byte var135 = 3;
            if (var28 >= var135) {
               break;
            }

            boolean[] var84 = ((FunTimeOne)var0).field12;
            boolean var85 = var84[var28];
            if (!var85) {
               var26 = var28;
               break;
            }

            float[] var86 = ((FunTimeOne)var0).field9;
            var30 = var86[var28];
            float[] var136 = ((FunTimeOne)var0).field8;
            var32 = var136[var28];
            var30 /= var32;
            float[] var138 = ((FunTimeOne)var0).field9;
            var32 = var138[var26];
            float[] var165 = ((FunTimeOne)var0).field8;
            var34 = var165[var26];
            var32 /= var34;
            float var201;
            int var89 = (var201 = var30 - var32) == 0.0F ? 0 : (var201 < 0.0F ? -1 : 1);
            if (var89 > 0) {
               var26 = var28;
            }

            var28++;
         }

         boolean[] var90 = ((FunTimeOne)var0).field12;
         boolean var91 = var90[var26];
         if (var91) {
            float[] var141 = ((FunTimeOne)var0).field6;
            var32 = var141[var26];
            float[] var167 = ((FunTimeOne)var0).field10;
            var34 = var167[var26];
            var32 -= var34;
            var32 /= var30;
            float var92 = var65 + var32;
            var1 = var92;
            float[] var145 = ((FunTimeOne)var0).field7;
            var32 = var145[var26];
            float[] var169 = ((FunTimeOne)var0).field11;
            var34 = var169[var26];
            var32 -= var34;
            var32 /= var30;
            var30 += var32;
            var2 = var30;
         }

         float[] var94 = ((FunTimeOne)var0).field6;
         var34 = var1 * var30;
         var36 = var2 * var30;
         var34 -= var36;
         var34 *= var30;
         var94[var26] = var34;
         float[] var95 = ((FunTimeOne)var0).field7;
         var34 = var1 * var30;
         var36 = var2 * var30;
         var34 += var36;
         var34 *= var30;
         var95[var26] = var34;
         float[] var96 = ((FunTimeOne)var0).field8;
         var36 = 2.0F;
         float[] var38 = ((FunTimeOne)var0).field6;
         float var194 = var38[var26];
         float[] var40 = ((FunTimeOne)var0).field7;
         float var198 = var40[var26];
         float var195 = vmHelper_6(var194, var198);
         var36 *= var195;
         float var196 = 48.0F;
         var36 /= var196;
         var34 = Math.max(var30, var36);
         var96[var26] = var34;
         float[] var97 = ((FunTimeOne)var0).field9;
         var34 = 0.0F;
         var97[var26] = var34;
         float[] var98 = ((FunTimeOne)var0).field10;
         float[] var179 = ((FunTimeOne)var0).field11;
         float var197 = 0.0F;
         var179[var26] = var197;
         var98[var26] = var197;
         boolean[] var99 = ((FunTimeOne)var0).field12;
         byte var180 = 1;
         var99[var26] = (var180 != 0);
         var32 = 0.0F;
         ((FunTimeOne)var0).floatVal14 = var32;
         var32 = 2.0F;
         float[] var181 = ((FunTimeOne)var0).field8;
         var34 = var181[var26];
         FunTimeProfile var192 = ((FunTimeOne)var0).field2;
         var36 = var192.floatVal32;
         var34 *= var36;
         var32 = Math.max(var32, var34);
         Random var184 = ((FunTimeOne)var0).field1;
         var34 = var184.nextFloat();
         var32 += var34;
         ((FunTimeOne)var0).floatVal15 = var32;
         byte var153 = 0;
         ((FunTimeOne)var0).intVal2 = var153;
      }
   }
}
