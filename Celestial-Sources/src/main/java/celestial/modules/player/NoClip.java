// Deobfuscated: rrlv_3 -> NoClip | No Clip [Player] (Celestial Beta 1.16.5)
package celestial.modules.player;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.cb_3;
import celestial.rjU_2;
import celestial.rrLz_1;
import celestial.rrnZ_2;
public class NoClip extends Module implements rrnZ_2 {
   private static boolean[] id_break;
   private static String[] id_byte;
   private static double[] id_protected;
   private static short[] id_throws;

   public NoClip() {
      super(id_byte[0], id_byte[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_throws[0]]);
   }

   private static void ntfClinit() {
      id_continue();
      id_super();
      id_this();
      id_new();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_throws = new short[]{3, 57, 57};
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -5469382177533792819L;
   }

   @EventTarget
   public void id_class(rrLz_1 var1) {
      if (((cb_3)id_import.id_class[id_throws[1]]).BW()) {
         rjU_2 var2 = var1.id_catch();
         if (var1.id_private()) {
            var1.id_protected(id_break[0]);
         }

         if (var1.id_catch().id_byte > id_protected[0] || ((cb_3)id_import.id_class[id_throws[2]]).h()) {
            var1.id_break(id_break[1]);
         }

         var2.id_byte = Math.min(var2.id_byte, id_protected[1]);
      }
   }

   @Override
   public void id_class() {
      this.id_byte(id_break[2]);
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 838209568;
   }

   private static void id_continue() {
      id_break = new boolean[]{true, true, false};
   }

   private static void id_new() {
      id_protected = new double[]{0.0, 99999.0};
   }

   private static void id_super() {
      id_byte = new String[]{new String("No Clip"), new String("Позволяет проходить сквозь\nблоки")};
   }
}
