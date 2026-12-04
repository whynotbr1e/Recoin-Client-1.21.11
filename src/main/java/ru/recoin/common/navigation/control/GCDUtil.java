package ru.recoin.common.navigation.control;

import net.minecraft.client.MinecraftClient;

public class GCDUtil {
   private static final MinecraftClient mc = MinecraftClient.getInstance();

   public static float getFixedRotation(float rot) {
      return getDeltaMouse(rot) * getGCDValue();
   }

   public static float getGCDValue() {
      return (float)(getGCD() * 0.15);
   }

   public static float getGCD() {
      double sensitivity = 0.5;
      if (mc != null && mc.options != null) {
         sensitivity = (Double)mc.options.getMouseSensitivity().getValue();
      }

      double f = sensitivity * 0.6F + 0.2F;
      return (float)(f * f * f * 8.0);
   }

   public static float getDeltaMouse(float delta) {
      return Math.round(delta / getGCDValue());
   }
}
