package ru.recoin.common.util.wardentest;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

public final class Class_5963b469 {
   public static double 字掤 = Double.NaN;
   public static double 字接 = Double.NaN;
   public static double 字掦;
   public static int 字控;
   public static double 字推;
   public static double 字掩 = Double.NaN;
   public static boolean 字措;
   public static int 字掫;

   public static void 方度(double var0, double var2) {
      字掤 = var0;
      字接 = var2;
   }

   public static void 方座() {
      字接 = Double.NaN;
      字掤 = Double.NaN;
   }

   public static void 方庬(double var0, double var2) {
      if (!Double.isNaN(字掤)) {
         double var4 = !(Math.abs(字掤) >= Math.abs(字接)) ? 字接 : 字掤;
         double var6 = !(Math.abs(字掤) >= Math.abs(字接)) ? var2 : var0;
         字接 = Double.NaN;
         字掤 = Double.NaN;
         if (!(Math.abs(var4) < 0.5) && !(Math.abs(var6) < 1.0E-9)) {
            double var8 = Math.abs(var6 / var4);
            if (字推 > 0.0) {
               if (!方庩(var8, 字推)) {
                  字掫++;
               } else {
                  字掫 = 0;
               }
            }

            if (字掦 > 0.0 && 方庩(var8, 字掦)) {
               字控++;
            } else {
               字掦 = var8;
               字控 = 1;
            }

            if (字控 >= 3) {
               MinecraftClient var10 = MinecraftClient.getInstance();
               字推 = 字掦;
               字掩 = (Double)var10.options.getMouseSensitivity().getValue();
               字措 = 方庫(var10);
               字掫 = 0;
            }
         }
      }
   }

   public static boolean 方庩(double var0, double var2) {
      return Math.abs(var0 - var2) <= Math.max(var0, var2) * 0.003;
   }

   public static boolean 方庫(MinecraftClient var0) {
      return var0.player != null && var0.options.getPerspective().isFirstPerson() && var0.player.isUsingSpyglass();
   }

   public static double 方庪(MinecraftClient var0) {
      double var1 = (Double)var0.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
      double var3 = var1 * var1 * var1;
      return !方庫(var0) ? var3 * 8.0 : var3;
   }

   public static float 方庨() {
      MinecraftClient var0 = MinecraftClient.getInstance();
      if (var0.options.smoothCameraEnabled) {
         return 0.0F;
      }

      boolean var1 = 字推 > 0.0 && 字掫 < 2 && 字掩 == (Double)var0.options.getMouseSensitivity().getValue() && 字措 == 方庫(var0);
      return (float)((!var1 ? 方庪(var0) : 字推) * 0.15);
   }

   public static float 方庭(float var0) {
      float var1 = 方庨();
      return !(var1 <= 0.0F) ? Math.round(var0 / var1) * var1 : var0;
   }

   public static float[] 方庮(float var0, float var1, float var2, float var3, float[] var4, float var5) {
      ThreadLocalRandom var6 = ThreadLocalRandom.current();
      float var7 = MathHelper.wrapDegrees(var2 - var0);
      float var8 = var3 - var1;
      float var9 = (float)Math.sqrt(var7 * var7 + var8 * var8);
      if (!(var9 < 0.001F)) {
         float var10 = Math.min(var5, var9 * (0.42F + var6.nextFloat() * 0.18F) + 1.5F);
         float var11 = var4[0] * 1.6F + 6.0F + var6.nextFloat() * 4.0F;
         float var12 = Math.min(var9, Math.min(var10, var11));
         var4[0] = var12;
         float var13 = var12 / var9;
         float var14 = var7 * var13;
         float var15 = var8 * var13;
         if (var9 - var12 > 2.0F) {
            float var16 = var12 * 0.06F;
            var14 += (float)var6.nextGaussian() * var16;
            var15 += (float)var6.nextGaussian() * var16 * 0.6F;
         }

         var14 = 方庭(var14);
         var15 = 方庭(var15);
         return new float[]{var0 + var14, MathHelper.clamp(var1 + var15, -90.0F, 90.0F)};
      } else {
         var4[0] = 0.0F;
         return new float[]{var0, var1};
      }
   }
}
