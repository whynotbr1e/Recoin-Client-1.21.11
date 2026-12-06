// Deobfuscated: rrlZ_2 -> GhostHand | Ghost Hand [Player] (Celestial Beta 1.16.5)
package celestial.modules.player;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.gm_3;
import celestial.rJZ;
import celestial.rfH_2;
import celestial.rff_3;
import celestial.rrAW;
import celestial.rrAk_1;
import celestial.ryO_2;
import celestial.xc_3;
public class GhostHand extends Module {
   private static String[] id_break;
   private static short[] id_byte;
   private static boolean[] id_protected;

   public GhostHand() {
      super(id_break[0], id_break[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_byte[0]]);
   }

   private static void ntfClinit() {
      id_super();
      id_continue();
      id_new();
   }

   static {
      ntfClinit();
   }

   @EventTarget(id_class = -200)
   public void id_class(rrAW var1) {
      var1.id_class(id_protected[0]);
   }

   @EventTarget(id_class = -200)
   public void id_class(rrAk_1 var1) {
      rff_3 var2 = var1.id_break();
      if (var2 != null) {
         xc_3 var3 = var1.id_class();
         rfH_2 var4 = var2.id_class();
         rJZ var5 = var3.id_break().id_class(var3, (gm_3)id_import.id_class[id_byte[1]], var4);
         ryO_2 var6 = ((gm_3)id_import.id_class[id_byte[2]]).id_class(var4);
         if (var5 == null && var6 == null) {
            var1.id_class((rff_3)null);
         }
      }
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 1777638947;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 3755017694607256116L;
   }

   private static void id_continue() {
      id_break = new String[]{new String("Ghost Hand"), new String("Позволяет взаимодействовать с\nконтейнерами сквозь стены")};
   }

   private static void id_new() {
      id_byte = new short[]{3, 56, 56};
   }

   private static void id_super() {
      id_protected = new boolean[]{true};
   }
}
