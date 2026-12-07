package ru.recoin.common.util.wardentest;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.math.MathHelper;

public final class Class_5a1bdde7 {
   public static final float 字搝 = 0.45F;
   public static final float 字搞 = 0.7F;
   public static final float 字搟 = 1.1F;
   public static final int 字搠 = 12;
   public static final int 字搡 = 6;
   private final WardenRotationPredictor predictor = new WardenRotationPredictor();
   private final float[] predictedTurn = new float[2];
   private WardenRotationModel model;
   private boolean modelLoaded;
   public float 字搥;
   public float 字搦;
   public float 字搧;
   public float 字搨;
   public boolean 字搩;
   public int 字搪;

   public void invalidateModel() {
      this.model = null;
      this.modelLoaded = false;
      this.predictor.方娳();
   }

   public void 方彃() {
      this.方彄(false);
   }

   public void 方彄(boolean var1) {
      ThreadLocalRandom var2 = ThreadLocalRandom.current();
      this.predictor.方娳();
      this.字搩 = var1;
      this.字搥 = !var1 ? 16.0F + var2.nextFloat() * 26.0F : 38.0F + var2.nextFloat() * 30.0F;
      this.字搦 = !var1 ? 0.3F + var2.nextFloat() * 0.28F : 0.48F + var2.nextFloat() * 0.22F;
      this.字搨 = !var1 ? 5.0F + var2.nextFloat() * 5.0F : 14.0F + var2.nextFloat() * 10.0F;
      this.字搧 = 0.0F;
      this.字搪 = 0;
   }

   public float[] 方彆(float var1, float var2, float var3, float var4) {
      ThreadLocalRandom var5 = ThreadLocalRandom.current();
      float var6 = MathHelper.wrapDegrees(var3 - var1);
      float var7 = var4 - var2;
      float var8 = (float)Math.sqrt(var6 * var6 + var7 * var7);
      if (var8 < 0.001F) {
         this.字搧 = 0.0F;
         return new float[]{var1, var2};
      }

      if (this.字搪 <= 0) {
         if (!this.字搩 && var8 > 10.0F && this.字搧 > 4.0F && var5.nextFloat() < 0.07F) {
            this.字搪 = 1;
         }

         float var9 = Math.min(this.字搥, var8 * (this.字搦 + var5.nextFloat() * 0.14F) + 1.2F);
         float var10 = this.字搧 * (1.45F + var5.nextFloat() * 0.35F) + this.字搨;
         float var11 = Math.min(var8, Math.min(var9, var10));
         float var12 = var6 / var8 * var11;
         float var13 = var7 / var8 * var11;
         if (!this.modelLoaded) {
            this.model = WardenRotationModel.loadSelected();
            this.modelLoaded = true;
         }
         if (this.model != null && this.predictor.方娴(this.model, var1, var2, var3, var4,
            3.0F, 3.0F, 3.0, 0.45F * this.model.方娘(var5.nextFloat()), 12, 0.7F, 6, 1.1F, this.predictedTurn)) {
            float blend = !this.字搩 ? 0.45F + var5.nextFloat() * 0.25F : 0.25F + var5.nextFloat() * 0.2F;
            var12 = MathHelper.lerp(blend, var12, this.predictedTurn[0]);
            var13 = MathHelper.lerp(blend, var13, this.predictedTurn[1]);
            float speed = (float)Math.sqrt(var12 * var12 + var13 * var13);
            float limit = Math.min(var8, this.字搥 * 1.25F);
            if (speed > limit) {
               var12 *= limit / speed;
               var13 *= limit / speed;
            }
         } else if (var8 - var11 > 2.0F) {
            float var15 = var11 * 0.07F;
            var12 += (float)var5.nextGaussian() * var15;
            var13 += (float)var5.nextGaussian() * var15 * 0.6F;
         }

         this.字搧 = (float)Math.sqrt(var12 * var12 + var13 * var13);
         var12 = Class_5963b469.方庭(var12);
         var13 = Class_5963b469.方庭(var13);
         return new float[]{var1 + var12, MathHelper.clamp(var2 + var13, -90.0F, 90.0F)};
      } else {
         this.字搪--;
         this.字搧 *= 0.4F;
         return new float[]{var1, var2};
      }
   }

   public static boolean 方彂(float var0, float var1, float var2, float var3, float var4) {
      float var5 = Math.max(var4, Class_5963b469.方庨() * 1.5F);
      return Math.abs(MathHelper.wrapDegrees(var2 - var0)) <= var5 && Math.abs(var3 - var1) <= var5;
   }
}
