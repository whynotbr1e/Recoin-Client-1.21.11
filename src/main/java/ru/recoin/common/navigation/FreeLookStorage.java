package ru.recoin.common.navigation;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class FreeLookStorage {
   private static final MinecraftClient mc = MinecraftClient.getInstance();
   private static final Set<String> ACTIVE_SOURCES = ConcurrentHashMap.newKeySet();
   private static boolean active;
   private static float freeYaw;
   private static float freePitch;

   public static boolean isActive() {
      return active || !ACTIVE_SOURCES.isEmpty();
   }

   public static void setActive(boolean value) {
      setActive("default", value);
   }

   public static void setActive(String source, boolean value) {
      boolean wasActive = isActive();
      if (value) {
         ACTIVE_SOURCES.add(source);
         active = true;
         if (!wasActive && mc.player != null) {
            freeYaw = mc.player.getYaw();
            freePitch = mc.player.getPitch();
         }
      } else {
         ACTIVE_SOURCES.remove(source);
         if (ACTIVE_SOURCES.isEmpty()) {
            active = false;
            if (wasActive && mc.player != null) {
               mc.player.setYaw(freeYaw);
               mc.player.setPitch(freePitch);
               mc.player.lastYaw = freeYaw;
               mc.player.lastPitch = freePitch;
               mc.player.headYaw = freeYaw;
               mc.player.lastHeadYaw = freeYaw;
               mc.player.bodyYaw = freeYaw;
               mc.player.lastBodyYaw = freeYaw;
            }
         }
      }
   }

   public static float getFreeYaw() {
      return freeYaw;
   }

   public static void setFreeYaw(float yaw) {
      freeYaw = yaw;
   }

   public static float getFreePitch() {
      return freePitch;
   }

   public static void setFreePitch(float pitch) {
      freePitch = pitch;
   }

   public static void rotateTowards(double deltaYaw, double deltaPitch) {
      freeYaw += (float)deltaYaw * 0.15F;
      freePitch = MathHelper.clamp(freePitch + (float)deltaPitch * 0.15F, -90.0F, 90.0F);
   }
}
