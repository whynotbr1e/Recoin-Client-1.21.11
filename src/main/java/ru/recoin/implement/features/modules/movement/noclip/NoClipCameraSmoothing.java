package ru.recoin.implement.features.modules.movement.noclip;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

public final class NoClipCameraSmoothing {
   private static final long DURATION_NANOS = 300000000L;
   private static ClientPlayerEntity player;
   private static Vec3d lastPosition;
   private static Vec3d transitionStart;
   private static long startedAt;
   private static boolean transitioning;
   private static final double DURATION = 3.0E8;
   private static final double CUBIC = 3.0;
   private static final double QUADRATIC = 2.0;

public static void beginTransition(ClientPlayerEntity localPlayer) {
      if (localPlayer != null && player == localPlayer && lastPosition != null) {
         transitionStart = lastPosition;
         startedAt = System.nanoTime();
         transitioning = true;
      } else {
         transitioning = false;
      }
   }

public static Vec3d smooth(ClientPlayerEntity localPlayer, Vec3d targetPosition) {
      if (player != localPlayer) {
         reset();
         player = localPlayer;
      }

      if (transitioning && transitionStart != null) {
         double progress = (System.nanoTime() - startedAt) / DURATION;
         if (progress >= 1.0) {
            transitioning = false;
            transitionStart = null;
            lastPosition = targetPosition;
            return targetPosition;
         } else {
            progress = Math.max(0.0, progress);
            double easedProgress = progress * progress * (CUBIC - QUADRATIC * progress);
            lastPosition = new Vec3d(transitionStart.x + (targetPosition.x - transitionStart.x) * easedProgress, transitionStart.y + (targetPosition.y - transitionStart.y) * easedProgress, transitionStart.z + (targetPosition.z - transitionStart.z) * easedProgress);
            return lastPosition;
         }
      } else {
         lastPosition = targetPosition;
         return targetPosition;
      }
   }

   public static void reset() {
      player = null;
      lastPosition = null;
      transitionStart = null;
      startedAt = 0L;
      transitioning = false;
   }

   private NoClipCameraSmoothing() {
   }
}
