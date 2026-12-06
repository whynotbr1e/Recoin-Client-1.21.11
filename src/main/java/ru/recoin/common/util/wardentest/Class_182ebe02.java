package ru.recoin.common.util.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import ru.recoin.mixins.wardentest.WardenTestClientPlayerEntityAccessor;

public final class Class_182ebe02 {
   public static Class_512dec76 字摏 = new Class_512dec76();
   public static final int 字摐 = 30;
   public static final float 字摑 = 38.0F;
   public static ClientPlayerEntity 字摒;
   public static Object 字摓;
   public static float 字摔;
   public static float 字摕;
   public static float 字摖;
   public static float 字摗;
   public static boolean 字摘;
   public static boolean 字摙;
   public static boolean 字摚;
   public static boolean 字摛;
   public static float 字摜;
   public static float 字摝;
   public static Class_5a1bdde7 字摞 = new Class_5a1bdde7();
   public static float[] 字摟 = new float[1];
   public static int 字摠;
   public static int 字摡;
   public static int 字摢;

   public static void 方彻(ClientPlayerEntity var0, float var1, float var2, int var3) {
      方彺(null, var0, var1, var2, var3);
   }

   public static void 方彺(Object var0, ClientPlayerEntity var1, float var2, float var3, int var4) {
      字摛 = false;
      boolean var5 = 字摓 == var0 && 字摒 == var1 && 字摡 > 0 && !字摘 && Math.abs(MathHelper.wrapDegrees(var2 - 字摔)) < 0.5F && Math.abs(var3 - 字摕) < 0.5F;
      字摓 = var0;
      if (!var5) {
         字摢 = 0;
      }

      if (字摘) {
         字摘 = false;
         字摙 = false;
      }

      字摒 = var1;
      float var6 = ((WardenTestClientPlayerEntityAccessor)var1).nightix$lastSentYaw();
      字摔 = var6 + MathHelper.wrapDegrees(var2 - var6);
      字摕 = MathHelper.clamp(var3, -90.0F, 90.0F);
      if (!var5) {
         字摜 = 字摔;
         字摝 = 字摕;
      }

      字摡 = Math.max(!var5 ? 0 : 字摡, var4);
   }

   public static void 方彾(Object var0, ClientPlayerEntity var1, float var2, float var3, int var4) {
      方彺(var0, var1, var2, var3, var4);
      字摛 = true;
   }

   public static boolean 方徂(Object var0, ClientPlayerEntity var1) {
      return 方彸(var1) && 字摓 == var0;
   }

   public static void 方徇(Object var0) {
      if (字摓 == var0) {
         方徆();
      }
   }

   public static void 方很(Object var0) {
      if (字摓 == var0 && 方彸(字摒) && !字摙) {
         字摛 = false;
         字摘 = true;
         字摙 = true;
         字摚 = false;
         字摠 = 0;
         字摟[0] = 0.0F;
         字摜 = 字摔;
         字摝 = 字摕;
      }
   }

   public static void 方彽(ClientPlayerEntity var0, float var1, float var2, int var3) {
      方征(var0, var1, var2, var3, false);
   }

   public static void 方彼(ClientPlayerEntity var0, float var1, float var2, int var3) {
      方征(var0, var1, var2, var3, true);
   }

   public static void 方征(ClientPlayerEntity var0, float var1, float var2, int var3, boolean var4) {
      字摛 = false;
      字摓 = null;
      WardenTestClientPlayerEntityAccessor var5 = (WardenTestClientPlayerEntityAccessor)var0;
      boolean var6 = 字摒 == var0 && 字摡 > 0 && 字摘;
      boolean var7 = var6 && !字摙 && Math.abs(MathHelper.wrapDegrees(var1 - 字摖)) < 0.5F && Math.abs(var2 - 字摗) < 0.5F;
      if (!var6) {
         字摔 = var5.nightix$lastSentYaw();
         字摕 = var5.nightix$lastSentPitch();
         字摟[0] = 0.0F;
      }

      if (!var7) {
         字摢 = 0;
         字摠 = 0;
      }

      if (!var6) {
         字摜 = 字摔;
         字摝 = 字摕;
      }

      if (var4 && (!var6 || !字摚 || !var7)) {
         字摞.方彄(true);
      }

      字摚 = var4;
      字摒 = var0;
      字摘 = true;
      字摙 = false;
      字摖 = 字摔 + MathHelper.wrapDegrees(var1 - 字摔);
      字摗 = MathHelper.clamp(var2, -90.0F, 90.0F);
      字摡 = Math.max(!var7 ? 0 : 字摡, var3);
   }

   public static boolean 方彸(ClientPlayerEntity var0) {
      if (字摒 != null && 字摒 != MinecraftClient.getInstance().player) {
         方徆();
      }

      return var0 != null && 字摒 == var0 && 字摡 > 0;
   }

   public static boolean 方徉(ClientPlayerEntity var0) {
      return 方彸(var0) && 字摢 > 0 && !字摙;
   }

   public static void 方彿(ClientPlayerEntity var0) {
      if (方彸(var0)) {
         if (字摘) {
            if (!字摙) {
               字摙 = true;
               字摠 = 0;
               if (字摚) {
                  字摞.方彄(true);
               }
            }
         } else {
            方徆();
         }
      }
   }

   public static float 方徊() {
      return 字摔;
   }

   public static float 方律(float var0) {
      return !字摛 ? MathHelper.lerpAngleDegrees(var0, 字摜, 字摔) : 字摔;
   }

   public static float 方径(float var0) {
      return !字摛 ? MathHelper.lerp(var0, 字摝, 字摕) : 字摕;
   }

   public static float 方徃() {
      return 字摕;
   }

   public static void 方徆() {
      字摏.方嫡();
      字摒 = null;
      字摓 = null;
      字摡 = 0;
      字摢 = 0;
      字摘 = false;
      字摙 = false;
      字摚 = false;
      字摛 = false;
      字摟[0] = 0.0F;
   }

   public static boolean 方往(float var0, float var1) {
      float var2 = Math.max(0.35F, Class_5963b469.方庨() * 1.5F);
      return Math.abs(MathHelper.wrapDegrees(var0 - 字摔)) <= var2 && Math.abs(var1 - 字摕) <= var2;
   }

   public static void 方彶(ClientPlayerEntity var0) {
      if (方彸(var0)) {
         字摜 = 字摔;
         字摝 = 字摕;
         if (字摘) {
            float var1 = !字摙 ? 字摖 : var0.getYaw();
            float var2 = !字摙 ? 字摗 : var0.getPitch();
            if (!方往(var1, var2)) {
               float[] var3 = !字摚 ? Class_5963b469.方庮(字摔, 字摕, var1, var2, 字摟, 38.0F) : 字摞.方彆(字摔, 字摕, var1, var2);
               字摔 = var3[0];
               字摕 = var3[1];
               字摠++;
            }
         }

         字摏.方嫙(var0, 字摔, 字摕, true);
      }
   }

   public static void 方彴() {
      字摏.方嫢();
   }

   public static void 方待(ClientPlayerEntity var0) {
      字摏.方嫠(var0);
   }

   public static void 方役(ClientPlayerEntity var0) {
      字摏.方嫜(var0);
   }

   public static void 方彷(ClientPlayerEntity var0) {
      if (方彸(var0)) {
         float var1 = ((WardenTestClientPlayerEntityAccessor)var0).nightix$lastSentYaw();
         float var2 = var1 + MathHelper.wrapDegrees(字摔 - var1);
         字摖 = 字摖 + (var2 - 字摔);
         字摜 = 字摜 + (var2 - 字摔);
         字摔 = var2;
         字摏.方嫙(var0, 字摔, 字摕, false);
      }
   }

   public static void 方彵(ClientPlayerEntity var0) {
      字摏.方嫢();
      字摏.方嫣();
      if (方彸(var0)) {
         if (字摘) {
            if (!字摙) {
               if (!方往(字摖, 字摗)) {
                  if (字摠 > 30) {
                     字摙 = true;
                     字摠 = 0;
                     if (字摚) {
                        字摞.方彄(true);
                     }
                  }
               } else {
                  字摢++;
                  if (--字摡 <= 0) {
                     字摙 = true;
                     字摠 = 0;
                     if (字摚) {
                        字摞.方彄(true);
                     }
                  }
               }
            } else {
               if (方往(var0.getYaw(), var0.getPitch()) || 字摠 > 30) {
                  方徆();
               }
            }
         } else {
            字摢++;
            if (--字摡 <= 0) {
               方徆();
            }
         }
      }
   }
}
