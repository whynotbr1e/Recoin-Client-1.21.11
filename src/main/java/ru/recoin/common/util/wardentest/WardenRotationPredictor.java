package ru.recoin.common.util.wardentest;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.math.MathHelper;

final class WardenRotationPredictor {
   public static final float 字左 = 20.0F;
   public float[] 字巧;
   public float 字巨 = 20.0F;
   public float 字巩;
   public float 字巪;
   public float 字巫;
   public float 字巬;
   public float 字巭;
   public float 字差;
   public float 字巯;
   public float 字巰;
   public float 字己;
   public float 字已;
   public float 字巳;
   public float 字巴;
   public float 字巵;
   public float 字巶;
   public float 字巷;
   public float 字巸 = 5.0F;
   public float 字巹 = 15.0F;
   public double 字巺 = 3.0;
   public boolean 字巻;
   public WardenRotationSamples 字巼;
   public String 字巽;

   public boolean 方娫() {
      return this.字巧 != null;
   }

   public void 方娪(WardenRotationModel var1, float var2, float var3, float var4, float var5) {
      this.字巧 = var1.方娠();
      this.字巪 = var4;
      this.字巫 = var5;
      this.字巩 = 0.0F;
      this.字巰 = 0.0F;
      this.字己 = 0.0F;
      this.字已 = 0.0F;
      this.字巳 = 0.0F;
      this.字巴 = 0.0F;
      this.字巵 = 0.0F;
      this.字巶 = 0.0F;
      this.字巷 = 0.0F;
      this.字巬 = this.字差 = MathHelper.wrapDegrees(var4 - var2);
      this.字巭 = this.字巯 = var5 - var3;
      this.字巻 = false;
      if (this.字巼 == null || this.字巽 == null || !this.字巽.equals(var1.字巘)) {
         this.字巼 = WardenRotationSamples.load(var1.字巘);
         this.字巽 = var1.字巘;
      }
   }

   public void 方娳() {
      this.字巧 = null;
      this.字巩 = 0.0F;
   }

   public void 方娮() {
      this.字巨 = 0.0F;
   }

   public void 方娵() {
      this.字巨 = Math.min(this.字巨 + 1.0F, 20.0F);
   }

   public boolean 方娴(
      WardenRotationModel var1,
      float var2,
      float var3,
      float var4,
      float var5,
      float var6,
      float var7,
      double var8,
      float var10,
      int var11,
      float var12,
      int var13,
      float var14,
      float[] var15
   ) {
      if (var1 == null) {
         return false;
      }

      if (this.字巧 == null) {
         this.方娪(var1, var2, var3, var4, var5);
      }

      this.字巸 = var6;
      this.字巹 = var7;
      this.字巺 = var8;
      float var16 = WardenRotationModel.方娝();
      float var17 = MathHelper.wrapDegrees(var4 - this.字巪);
      float var18 = var5 - this.字巫;
      this.字巪 = var4;
      this.字巫 = var5;
      float var19 = MathHelper.wrapDegrees(var4 - var2);
      float var20 = var5 - var3;
      float[] var21 = var1.方娚(this.方娩(var1, var17, var18), this.字巧);
      float var22 = 0.0F;
      float var23 = 0.0F;
      boolean var24 = this.字巩 >= Math.min(var11, var1.方娛());
      ThreadLocalRandom var25 = ThreadLocalRandom.current();
      if (var24 || var25.nextFloat() >= WardenRotationModel.方娧(var21[0])) {
         float var26 = Float.MAX_VALUE;

         for (int var27 = var13; var27 > 0; var27--) {
            int var28 = 1 + 6 * var1.方娖(var21, var25.nextFloat());
            float var29 = WardenRotationModel.方娗(var21[var28 + 5]);
            float var30 = (float)Math.sqrt(Math.max(0.0F, 1.0F - var29 * var29));
            float var31 = WardenRotationModel.方娜();
            float var32 = var29 * var31 + var30 * WardenRotationModel.方娜();
            float var33 = 方娬(var14 * var1.方娦(var21[var28 + 1], var21[var28 + 3], true, var31, var12), var16);
            float var34 = 方娬(var14 * var1.方娦(var21[var28 + 2], var21[var28 + 4], false, var32, var12), var16);
            float var35 = Math.abs((float)Math.hypot(MathHelper.wrapDegrees(var19 - var33) / this.字巸, (var20 - var34) / this.字巹) - var10);
            if (var35 < var26) {
               var26 = var35;
               var22 = var33;
               var23 = var34;
            }
         }
      }

      if (var24 && var22 == 0.0F && var23 == 0.0F) {
         if (!(Math.abs(var19) >= Math.abs(var20))) {
            var23 = Math.copySign(var16, var20);
         } else {
            var22 = Math.copySign(var16, var19);
         }
      }

      if (this.字巼 != null && this.字巼.available()) {
         float[] var37 = new float[]{var22, var23};
         this.字巼.blend(var37, var19, var20, var8, this.字巻, this.字巨);
         var22 = var37[0];
         var23 = var37[1];
      }

      this.字巩 = var22 == 0.0F && var23 == 0.0F ? this.字巩 + 1.0F : 0.0F;
      float var38 = MathHelper.clamp(var3 + var23, -90.0F, 90.0F);
      var23 = var38 - var3;
      float var39 = var22 - this.字巰;
      float var40 = var23 - this.字己;
      if (Math.abs(var22) > 1.0E-4F) {
         this.字巴 = this.字巴 + (Math.abs(var22) - this.字巴) * 0.24F;
      }

      if (Math.abs(var23) > 1.0E-4F) {
         this.字巵 = this.字巵 + (Math.abs(var23) - this.字巵) * 0.24F;
      }

      this.字巶 = this.字巶 + (Math.abs(var39) * 0.55F - this.字巶) * 0.3F;
      this.字巷 = this.字巷 + (Math.abs(var40) * 0.55F - this.字巷) * 0.3F;
      this.字已 = this.字巰;
      this.字巳 = this.字己;
      this.字巰 = var22;
      this.字己 = var23;
      this.字差 = this.字巬;
      this.字巯 = this.字巭;
      this.字巬 = MathHelper.wrapDegrees(var4 - (var2 + var22));
      this.字巭 = var5 - var38;
      this.字巻 = Math.abs(this.字巬) <= this.字巸 && Math.abs(this.字巭) <= this.字巹;
      var15[0] = var22;
      var15[1] = var23;
      return true;
   }

   public float 方娲() {
      float var1 = Math.max(WardenRotationModel.方娝(), 0.05F);
      float var2 = !(this.字巴 > 1.0E-4F) ? Math.abs(this.字巰) : this.字巴;
      return MathHelper.clamp(var2, var1, 45.0F);
   }

   public float 方娰() {
      float var1 = Math.max(WardenRotationModel.方娝(), 0.05F);
      float var2 = !(this.字巵 > 1.0E-4F) ? Math.abs(this.字己) : this.字巵;
      return MathHelper.clamp(var2, var1, 30.0F);
   }

   public float 方娱() {
      return MathHelper.clamp(this.字巶, 0.0F, Math.max(0.15F, this.方娲() * 0.85F));
   }

   public float 方娯() {
      return MathHelper.clamp(this.字巷, 0.0F, Math.max(0.1F, this.方娰() * 0.85F));
   }

   public float[] 方娩(WardenRotationModel var1, float var2, float var3) {
      return new float[]{
         方娭(this.字巬),
         方娭(this.字巭),
         方娭(MathHelper.wrapDegrees(this.字巬 - this.字差)),
         方娭(this.字巭 - this.字巯),
         方娭(var2),
         方娭(var3),
         方娭(this.字巰),
         方娭(this.字己),
         方娭(this.字已),
         方娭(this.字巳),
         方娭(this.字巬 / this.字巸),
         方娭(this.字巭 / this.字巹),
         (float)Math.log(Math.max(this.字巺, 0.05) + 0.5) / 2.0F,
         (float)Math.log(this.字巸) / 3.0F,
         !this.字巻 ? 0.0F : 1.0F,
         this.字巨 / 20.0F,
         this.字巩 / var1.方娛()
      };
   }

   public static float 方娭(float var0) {
      return (float)(Math.log(var0 + Math.sqrt(var0 * var0 + 1.0)) / 3.0);
   }

   public static float 方娬(float var0, float var1) {
      return !(var1 > 0.0F) ? var0 : Math.round(var0 / var1) * var1;
   }
}
