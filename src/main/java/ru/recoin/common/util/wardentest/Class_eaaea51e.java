package ru.recoin.common.util.wardentest;

import java.util.Random;

public final class Class_eaaea51e {
   public static double[] 字嵽 = new double[]{0.45, 1.0, 0.35};
   public static final double 字嵾 = 1.68;
   public Random 字嵿;
   public Random 字嶀;
   public Class_eaaea51eSupport_5752b2e2[] 字嶁 = Class_eaaea51eSupport_5752b2e2.values();
   public int 字嶂 = this.字嶁.length;
   public Class_eaaea51eSupport_5752b2e2 字嶃 = Class_eaaea51eSupport_5752b2e2.IN_OUT_SINE;
   public Class_eaaea51eSupport_5752b2e2 字嶄 = Class_eaaea51eSupport_5752b2e2.OUT_SINE;
   public int 字嶅 = Integer.MIN_VALUE;
   public int 字嶆;
   public int 字嶇;
   public int 字嶈;
   public int 字嶉;
   public Class_eaaea51eSupport_f58f4d32 字嶊;
   public double 字嶋;
   public double 字嶌;
   public double 字嶍;
   public double 字嶎;
   public double 字嶏;
   public double 字嶐;
   public double 字嶑;
   public double 字嶒;
   public double 字嶓;
   public double 字嶔;
   public double 字嶕;
   public double 字嶖;
   public double 字嶗;
   public double 字嶘;
   public double 字嶙;
   public double 字嶚;
   public double 字嶛;
   public int 字嶜;
   public double 字嶝;
   public double 字嶞 = 1.0;
   public double 字嶟;
   public double 字嶠;
   public double 字嶡;
   public double 字嶢;
   public Class_eaaea51eSupport_7a8dab7f 字嶣 = Class_eaaea51eSupport_7a8dab7f.AIM;
   public boolean 字嶤;
   public boolean 字嶥;
   public int 字嶦 = Integer.MIN_VALUE;
   public int 字嶧;
   public double 字嶨;
   public double 字嶩;
   public Class_eaaea51eSupport_f58f4d32 字嶪;
   public Class_21f2501eSupport_0fe262ba 字嶫;
   public int 字嶬 = -1;
   public Class_eaaea51eSupport_65fb3369 字嶭 = new Class_eaaea51eSupport_65fb3369(0.5, 0.58, 0.5);
   public Class_eaaea51eSupport_65fb3369 字嶮 = this.字嶭;
   public int 字嶯 = Integer.MIN_VALUE;
   public double 字嶰;
   public double 字嶱;
   public double 字嶲;
   public double 字嶳;

   public Class_eaaea51e(Random var1) {
      this.字嵿 = var1;
      this.字嶀 = new Random(var1.nextLong());
   }

   public void 方姬() {
      this.字嶅 = Integer.MIN_VALUE;
      this.字嶊 = null;
      this.字嶇 = this.字嶉 = 0;
      this.字嶑 = this.字嶒 = this.字嶓 = this.字嶔 = 0.0;
      this.字嶕 = this.字嶖 = this.字嶗 = this.字嶘 = 0.0;
      this.字嶏 = this.字嶐 = 0.0;
      this.字嶙 = this.字嶚 = this.字嶛 = 0.0;
      this.字嶜 = 0;
      this.字嶠 = this.字嶡 = this.字嶢 = 0.0;
      this.字嶣 = Class_eaaea51eSupport_7a8dab7f.AIM;
      this.字嶤 = false;
      this.字嶦 = Integer.MIN_VALUE;
      this.字嶪 = null;
      this.字嶥 = true;
      this.字嶫 = null;
      this.字嶬 = -1;
      this.字嶝 = this.字嵿.nextDouble() * Math.PI * 2.0;
      this.字嶭 = this.字嶮 = new Class_eaaea51eSupport_65fb3369(0.5, 0.58, 0.5);
      this.字嶯 = Integer.MIN_VALUE;
      this.字嶰 = this.字嶱 = this.字嶲 = 0.0;
      this.字嶳 = this.字嶝;
   }

   public Class_eaaea51eSupport_f58f4d32 gaze(int var1, float var2, float var3, float var4, float var5, float var6, float var7, boolean var8) {
      if (var1 == this.字嶦 && this.字嶪 != null) {
         return this.字嶪;
      }

      if (var1 < this.字嶦) {
         this.方姬();
      }

      Class_eaaea51eSupport_7a8dab7f var9 = !var8 ? Class_eaaea51eSupport_7a8dab7f.RELEASE : Class_eaaea51eSupport_7a8dab7f.AIM;
      if (!this.字嶤 || this.字嶣 != var9) {
         this.字嶇 = 0;
         this.字嶗 = this.字嶘 = 0.0;
         this.字嶥 = true;
         this.字嶤 = true;
         this.字嶧 = var1;
      }

      this.字嶣 = var9;
      this.字嶦 = var1;
      if (var9 == Class_eaaea51eSupport_7a8dab7f.AIM) {
         return this.字嶪 = new Class_eaaea51eSupport_f58f4d32(var4, var5);
      }

      boolean var10 = Math.abs(方姢(this.字嶨 - var4)) < var6 + 5.0F && Math.abs(this.字嶩 - var5) < var7 + 4.0F;
      if (var1 >= this.字嶧 || var10) {
         double var11 = !(Math.abs(方姢(var2 - var4)) > var6 + 4.0F) ? (!this.字嵿.nextBoolean() ? -1 : 1) : Math.signum(方姢(var2 - var4));
         this.字嶨 = var4 + var11 * (Math.min(75.0F, var6) + 7.0F + this.字嵿.nextDouble() * 12.0);
         this.字嶩 = 方姣(var3 * 0.5 + (this.字嵿.nextDouble() - 0.5) * 20.0, -65.0, 65.0);
         this.字嶧 = var1 + 13 + this.字嵿.nextInt(24);
      }

      return this.字嶪 = new Class_eaaea51eSupport_f58f4d32(
         (float)(this.字嶨 + Math.sin(var1 * 0.083 + this.字嶝) * 2.3), (float)方姣(this.字嶩 + Math.sin(var1 * 0.067 + this.字嶝) * 1.4, -85.0, 85.0)
      );
   }

   public Class_eaaea51eSupport_65fb3369 aimPoint(int var1, Class_eaaea51eSupport_1ab10a92 var2) {
      if (this.字嶯 == var1) {
         return this.字嶭;
      }

      if (this.字嶉 == 0 || var1 < this.字嶈 || var1 - this.字嶈 >= this.字嶉) {
         this.方姫(var1, false);
      }

      this.字嶳 = this.字嶳 + (0.19 + 方姣((var2.speed() + var2.targetSpeed()) * 0.13, 0.0, 0.11));
      double var3 = 方姣(0.5 + (this.字嶮.x - 0.5) * 0.55 + Math.sin(this.字嶳) * 0.3 + Math.sin(this.字嶳 * 0.43 + this.字嶝) * 0.08, 0.08, 0.92);
      double var5 = 方姣(
         0.53
            + (this.字嶮.y - 0.53) * 0.55
            + Math.sin(this.字嶳 * 0.73 + this.字嶝) * 0.29
            + Math.cos(this.字嶳 * 0.31) * 0.07
            + 方姣(var2.verticalSpeed() * 0.04, -0.04, 0.04),
         0.16,
         0.9
      );
      double var7 = 方姣(0.5 + (this.字嶮.z - 0.5) * 0.55 + Math.cos(this.字嶳 * 0.91 + this.字嶝) * 0.3 + Math.sin(this.字嶳 * 0.37) * 0.08, 0.08, 0.92);
      this.字嶰 = this.字嶰 + 方姣((var3 - this.字嶭.x) * 0.22 - this.字嶰 * 0.4, -0.028, 0.028);
      this.字嶱 = this.字嶱 + 方姣((var5 - this.字嶭.y) * 0.22 - this.字嶱 * 0.4, -0.028, 0.028);
      this.字嶲 = this.字嶲 + 方姣((var7 - this.字嶭.z) * 0.22 - this.字嶲 * 0.4, -0.028, 0.028);
      double var9 = Math.min(1.0, 0.112 / Math.max(1.0E-4, Math.sqrt(this.字嶰 * this.字嶰 + this.字嶱 * this.字嶱 + this.字嶲 * this.字嶲)));
      this.字嶰 *= var9;
      this.字嶱 *= var9;
      this.字嶲 *= var9;
      double var11 = 方姣(this.字嶭.x + this.字嶰, 0.08, 0.92);
      double var13 = 方姣(this.字嶭.y + this.字嶱, 0.16, 0.9);
      double var15 = 方姣(this.字嶭.z + this.字嶲, 0.08, 0.92);
      if (var11 == 0.08 || var11 == 0.92) {
         this.字嶰 *= -0.25;
      }

      if (var13 == 0.16 || var13 == 0.9) {
         this.字嶱 *= -0.25;
      }

      if (var15 == 0.08 || var15 == 0.92) {
         this.字嶲 *= -0.25;
      }

      this.字嶭 = new Class_eaaea51eSupport_65fb3369(var11, var13, var15);
      this.字嶯 = var1;
      return this.字嶭;
   }

   public void onAttack(int var1) {
      this.方姫(var1, true);
   }

   public void 方姫(int var1, boolean var2) {
      int var3 = 0;

      Class_eaaea51eSupport_65fb3369 var4;
      do {
         var4 = new Class_eaaea51eSupport_65fb3369(0.12 + this.字嵿.nextDouble() * 0.76, 0.2 + this.字嵿.nextDouble() * 0.66, 0.12 + this.字嵿.nextDouble() * 0.76);
      } while (方姥(this.字嶭, var4) < 0.25 && ++var3 < 12);

      if (方姥(this.字嶭, var4) < 0.25) {
         var4 = new Class_eaaea51eSupport_65fb3369(!(this.字嶭.x < 0.5) ? 0.14 : 0.86, !(this.字嶭.y < 0.53) ? 0.24 : 0.82, !(this.字嶭.z < 0.5) ? 0.14 : 0.86);
      }

      if (var2 && Math.abs(var4.y - this.字嶭.y) < 0.18) {
         var4 = new Class_eaaea51eSupport_65fb3369(var4.x, !(this.字嶭.y < 0.53) ? 0.24 : 0.82, var4.z);
      }

      this.字嶮 = var4;
      this.字嶈 = var1;
      int var5 = !var2 ? 9 + this.字嵿.nextInt(13) : 6 + this.字嵿.nextInt(6);
      this.字嶉 = Math.max(var5, (int)Math.ceil(方姥(this.字嶭, var4) * Math.PI / 0.22));
   }

   public Class_eaaea51eSupport_f58f4d32 方姭(int var1, float var2, float var3, float var4, float var5, float var6, Class_eaaea51eSupport_1ab10a92 var7) {
      if (var1 == this.字嶅 && this.字嶊 != null) {
         return this.字嶊;
      }

      if (var1 < this.字嶅) {
         this.方姬();
      }

      double var8 = Math.max(1.0E-4, var6);
      double var10 = 方姢(var4 - var2);
      double var12 = 方姣(var5, -90.0, 90.0) - var3;
      boolean var14 = this.字嶣 == Class_eaaea51eSupport_7a8dab7f.AIM;
      boolean var15 = this.字嶥 && var14;
      double var16 = !var14 ? 1.0 : 1.68;
      if (!this.字嶥 && this.字嶊 != null && var1 - this.字嶅 == 1) {
         double var18 = 方姢(var4 - this.字嶕);
         double var20 = var5 - this.字嶖;
         this.字嶗 = !(Math.abs(var18) < 35.0) ? 0.0 : 方姪(this.字嶗, var18, 0.65);
         this.字嶘 = !(Math.abs(var20) < 20.0) ? 0.0 : 方姪(this.字嶘, var20, 0.65);
      } else {
         this.字嶗 = this.字嶘 = 0.0;
      }

      this.字嶕 = var4;
      this.字嶖 = var5;
      this.字嶥 = false;
      if (this.字嶇 == 0 || (var1 - this.字嶆) * var16 >= this.字嶇 || Math.abs(方姢(var4 - this.字嶍)) > 85.0 || Math.abs(var5 - this.字嶎) > 40.0) {
         this.字嶋 = var2;
         this.字嶌 = var3;
         this.字嶍 = var4;
         this.字嶎 = var5;
         this.字嶏 = 方姨(var10, this.字嶗);
         this.字嶐 = 方姨(var12, this.字嶘);
         this.字嶆 = var1;
         this.字嶬 = Class_21f2501e.select(this.字嵿, Math.hypot(var10, var12), var7.distance(), var7.speed(), var7.targetSpeed(), this.字嶬);
         this.字嶫 = Class_21f2501e.get(this.字嶬);
         this.字嶇 = this.字嶫.ticks();
         this.字嶃 = this.方姤();
         this.字嶄 = this.方姤();
         this.字嶞 = 0.88 + this.字嵿.nextDouble() * 0.24;
         this.字嶟 = Math.abs(var10) > 8.0 && this.字嵿.nextDouble() < 0.13 ? Math.copySign(0.25 + this.字嵿.nextDouble() * 0.65, var10) : 0.0;
      }

      double var86 = (var1 - this.字嶆 + 1) * var16;
      double var87 = 方姣(var86 / this.字嶇, 0.0, 1.0);
      double var22 = 0.94 * this.字嶫.yawProgress(var86) + 0.06 * this.字嶃.apply(var87);
      double var24 = 0.94 * this.字嶫.pitchProgress(var86) + 0.06 * this.字嶄.apply(var87);
      double var26 = this.字嶋 + (方姢(this.字嶍 - this.字嶋) - this.字嶏) * var22 + this.字嶏 + 方姢(var4 - this.字嶍) + this.字嶟 * Math.sin(var87 * Math.PI);
      double var28 = 方姢(this.字嶍 - this.字嶋);
      double var30 = this.字嶎 - this.字嶌;
      double var32 = 方姣(this.字嶫.pitchArc(var86) * Math.abs(var28) * 0.22, -2.0, 2.0);
      double var34 = this.字嶌 + (this.字嶎 - this.字嶌 - this.字嶐) * var24 + this.字嶐 + var5 - this.字嶎 + var32;
      double var36 = 方姩(var7.distance());
      double var38 = 1.0
         + 方姣(var7.speed() * 0.5, 0.0, 0.24)
         + 方姣(var7.fallDistance() * 0.012, 0.0, 0.1)
         + Math.sin(方姣(var7.swing(), 0.0, 1.0) * Math.PI) * 0.07
         + 方姣(var7.targetSpeed() * 0.45, 0.0, 0.2)
         + 方姣(Math.abs(var7.verticalSpeed()) * 0.12, 0.0, 0.1)
         + 方姣(Math.abs(var7.closingSpeed()) * 0.3, 0.0, 0.12);
      this.字嶠 = 方姣(this.字嶠 * 0.94 + this.字嵿.nextGaussian() * 0.014, -0.12, 0.12);
      double var40 = 方姣(Math.abs(this.字嶗) / 85.0, 0.0, 0.16);
      double var42 = !var14 ? 0.72 : 1.36;
      double var44 = Math.max(0.04, Math.hypot(var28, var30) / this.字嶫.angle());
      double var46 = Math.max(var44, Math.abs(var30) / Math.max(1.0, this.字嶫.pitchMagnitude()));
      double var48 = var36 * var38 * this.字嶞 * (1.0 + this.字嶠 + var40) * var42;
      double var50 = Math.min(87.48002, Math.max(this.字嶫.peakYaw() * var44, Math.abs(this.字嶗) * 1.3 + 2.0) * var48);
      double var52 = Math.min(21.3000014, Math.min(Math.max(8.0, var50 * 0.65), Math.max(this.字嶫.peakPitch() * var46, Math.abs(this.字嶘) * 1.3 + 1.0) * var48));
      this.字嶙 = 方姣(this.字嶙 * 0.69 + this.字嶀.nextGaussian() * 0.24, -1.0, 1.0);
      this.字嶚 = 方姣(this.字嶚 * 0.84 + this.字嶀.nextGaussian() * 0.11, -1.0, 1.0);
      if (Math.abs(var10) > 4.0 && (var15 || this.字嶜 == 0 && this.字嶀.nextInt(24) == 0)) {
         double var54 = 1.05 + this.字嶀.nextDouble() * 0.55;
         this.字嶛 = !this.字嶀.nextBoolean() ? -var54 : var54;
         this.字嶜 = 字嵽.length;
      }

      double var88 = 0.0;
      if (this.字嶜 > 0) {
         var88 = this.字嶛 * 字嵽[字嵽.length - this.字嶜];
         this.字嶜--;
      }

      double var56 = !var14 ? 1.0 : 0.45 + 0.55 * 方姣(Math.hypot(var10, var12) / 12.0, 0.0, 1.0);
      double var58 = (this.字嶙 * 0.34 + var88) * var56;
      double var60 = (this.字嶚 * 0.22 - var88 * 0.12) * var56;
      double var62 = 方姢(var4 + var58 - var2);
      double var64 = 方姣(var5 + var60, -90.0, 90.0) - var3;
      double var66 = Math.max(var8 * 0.52, 0.055);
      double var68 = var36 * var38 * var42 * (1.0 + this.字嶠 * 0.5);
      double var70 = Math.min(69.955752, Math.max(4.0, this.字嶫.accelerationYaw() * var44) * var68);
      double var72 = Math.min(20.4, Math.max(2.0, this.字嶫.accelerationPitch() * var46) * var68);
      double var74 = Math.min(89.1643825, Math.max(6.0, this.字嶫.jerkYaw() * var44) * var68);
      double var76 = Math.min(32.1, Math.max(3.0, this.字嶫.jerkPitch() * var46) * var68);
      double var78 = 方姧(方姢(var26 + var58 - var2), var62, this.字嶑, var50, var70, var74, var66, this.字嶗, this.字嶡);
      double var80 = 方姧(var34 + var60 - var3, var64, this.字嶒, var52, var72, var76, var66, this.字嶘, this.字嶢);
      this.字嶡 = var78 - this.字嶑;
      this.字嶢 = var80 - this.字嶒;
      this.字嶑 = var78;
      this.字嶒 = var80;
      if (Math.abs(var62) <= var66) {
         this.字嶓 = 0.0;
      }

      if (Math.abs(var64) <= var66) {
         this.字嶔 = 0.0;
      }

      double var82 = 方姦(var78 + this.字嶓, var8, -var50, var50);
      double var84 = 方姦(var80 + this.字嶔, var8, Math.max(-var52, -90.0F - var3), Math.min(var52, 90.0F - var3));
      this.字嶓 = !(Math.abs(var62) <= var66) ? 方姣(var78 + this.字嶓 - var82, -var8, var8) : 0.0;
      this.字嶔 = !(Math.abs(var64) <= var66) ? 方姣(var80 + this.字嶔 - var84, -var8, var8) : 0.0;
      this.字嶅 = var1;
      return this.字嶊 = new Class_eaaea51eSupport_f58f4d32((float)(var2 + var82), (float)(var3 + var84));
   }

   public static double 方姧(double var0, double var2, double var4, double var6, double var8, double var10, double var12, double var14, double var16) {
      if (!(Math.abs(var2) <= var12)) {
         double var18 = 方姣(var0 + var14 * 0.15, -var6, var6);
         double var20 = 方姣(var18 - var4, -var8, var8);
         double var22 = var16 + 方姣(var20 - var16, -var10, var10);
         double var24 = var4 + 方姣(var22, -var8, var8);
         return 方姣(var24, -Math.min(var6, Math.abs(var2) + 0.24), Math.min(var6, Math.abs(var2) + 0.24));
      } else {
         return 0.0;
      }
   }

   public Class_eaaea51eSupport_5752b2e2 方姤() {
      if (this.字嶂 >= this.字嶁.length) {
         Class_eaaea51eSupport_5752b2e2 var1 = this.字嶁[this.字嶁.length - 1];

         for (int var2 = this.字嶁.length - 1; var2 > 0; var2--) {
            int var3 = this.字嵿.nextInt(var2 + 1);
            Class_eaaea51eSupport_5752b2e2 var4 = this.字嶁[var2];
            this.字嶁[var2] = this.字嶁[var3];
            this.字嶁[var3] = var4;
         }

         if (this.字嶁[0] == var1) {
            Class_eaaea51eSupport_5752b2e2 var5 = this.字嶁[0];
            this.字嶁[0] = this.字嶁[1];
            this.字嶁[1] = var5;
         }

         this.字嶂 = 0;
      }

      return this.字嶁[this.字嶂++];
   }

   public static double 方姨(double var0, double var2) {
      return !(var0 * var2 <= 0.0) && !(Math.abs(var0) > Math.abs(var2) * 2.0 + 8.0) ? Math.copySign(Math.min(Math.abs(var0), Math.abs(var2)), var0) : 0.0;
   }

   public static double 方姩(double var0) {
      double var2 = (Math.max(0.0, var0) - 2.6) / 1.65;
      return 0.86 + 0.14 * Math.exp(-var2 * var2);
   }

   public static double 方姦(double var0, double var2, double var4, double var6) {
      return 方姣(Math.round(var0 / var2), Math.ceil(var4 / var2), Math.floor(var6 / var2)) * var2;
   }

   public static double 方姢(double var0) {
      return var0 - Math.floor((var0 + 180.0) / 360.0) * 360.0;
   }

   public static double 方姥(Class_eaaea51eSupport_65fb3369 var0, Class_eaaea51eSupport_65fb3369 var1) {
      return Math.sqrt(Math.pow(var0.x - var1.x, 2.0) + Math.pow(var0.y - var1.y, 2.0) + Math.pow(var0.z - var1.z, 2.0));
   }

   public static double 方姪(double var0, double var2, double var4) {
      return var0 + (var2 - var0) * var4;
   }

   public static double 方姣(double var0, double var2, double var4) {
      return Math.max(var2, Math.min(var4, var0));
   }
}
