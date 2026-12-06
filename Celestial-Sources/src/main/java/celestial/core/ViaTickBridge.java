package celestial.core;

import celestial.Qw_1;
import celestial.Y;
import celestial.cb_3;
import celestial.q_1;
import celestial.rqr_3;
import celestial.rrAo_1;
import celestial.rrQX;
import offline.launcher.ViaProtocolDiagnostics;

public final class ViaTickBridge {
   private static volatile boolean registered;
   private static volatile boolean loggedMotion;
   private static volatile int movementInputIdx = -1;

   public static void registerIfReady() {
      if (registered) {
         return;
      }
      try {
         Object[] fields = rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a;
         if (fields != null && fields.length > 0 && fields[0] instanceof rrQX instance && instance.id_finally() != null) {
            synchronized (ViaTickBridge.class) {
               if (!registered) {
                  instance.id_finally().id_break(new ViaTickBridge());
                  registered = true;
                  System.out.println("via_tick_bridge_registered=true");
               }
            }
         }
      } catch (Throwable error) {
         System.out.println("via_tick_bridge_error=" + error.getClass().getName() + ":" + error.getMessage());
      }
   }

   @EventTarget
   public void onMotion(rrAo_1 event) {
      if (!loggedMotion) {
         loggedMotion = true;
         System.out.println("via_tick_bridge_motion_active=true");
      }
      boolean sprinting = event.id_protected();
      boolean sneaking = event.id_private();
      int inputFlags = snapshotInputFlags(sprinting, sneaking);
      ViaProtocolDiagnostics.onClientMotion(
         event.id_package(),
         event.id_catch(),
         event.id_break(),
         event.id_extends(),
         sprinting,
         sneaking,
         inputFlags
      );
   }

   private static rqr_3 getMovementInput() {
      try {
         Object pObj = MinecraftAccessor.id_import.id_class[57];
         if (!(pObj instanceof cb_3 player) || player.id_break == null) {
            return null;
         }
         int idx = movementInputIdx;
         if (idx >= 0 && idx < player.id_break.length && player.id_break[idx] instanceof rqr_3 mi) {
            return mi;
         }
         for (int i = 0; i < player.id_break.length; i++) {
            if (player.id_break[i] instanceof rqr_3 mi) {
               movementInputIdx = i;
               return mi;
            }
         }
      } catch (Throwable ignored) {
      }
      return null;
   }

   private static int snapshotInputFlags(boolean sprinting, boolean sneaking) {
      int flags = 0;
      try {
         rqr_3 mi = getMovementInput();
         if (mi != null) {
            if (mi.id_byte > 1.0E-4f) flags |= 0x01;       // forward
            else if (mi.id_byte < -1.0E-4f) flags |= 0x02; // backward
            if (mi.id_break > 1.0E-4f) flags |= 0x04;      // left
            else if (mi.id_break < -1.0E-4f) flags |= 0x08; // right
            if (mi.id_private) flags |= 0x10;              // jump
            if (mi.id_implements || sneaking) flags |= 0x20; // sneak
            if (sprinting) flags |= 0x40;                  // sprint
            return flags;
         }
         Object gsObj = MinecraftAccessor.id_import.id_class[20];
         if (gsObj instanceof Qw_1 gs) {
            if (gs.h != null && gs.h.id_protected()) flags |= 0x01;
            if (gs.J != null && gs.J.id_protected()) flags |= 0x02;
            if (gs.X != null && gs.X.id_protected()) flags |= 0x04;
            if (gs.x != null && gs.x.id_protected()) flags |= 0x08;
            if (gs.d != null && gs.d.id_protected()) flags |= 0x10;
            if ((gs.k != null && gs.k.id_protected()) || sneaking) flags |= 0x20;
            if ((gs.W != null && gs.W.id_protected()) || sprinting) flags |= 0x40;
         }
      } catch (Throwable ignored) {
      }
      return flags;
   }

   @EventTarget
   public void onTick(q_1 event) {
      Y[] phases = Y.values();
      if (phases.length >= 2 && event.id_class() == phases[1]) {
         ViaProtocolDiagnostics.onClientTickEnd();
      }
   }
}
