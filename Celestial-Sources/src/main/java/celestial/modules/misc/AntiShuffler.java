// Deobfuscated: rrHQ -> AntiShuffler | Anti Shuffler [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.cb_3;
import celestial.cq_3;
import celestial.rhz_3;
import celestial.rrLu_1;
import celestial.rrfo_3;
import celestial.rvm_3;
import celestial.uR_2;
public class AntiShuffler extends Module {
   private static String[] id_break;
   private static short[] id_byte;
   private static boolean[] id_protected;

   public AntiShuffler() {
      super(id_break[0], id_break[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_byte[0]]);
   }

   private static void ntfClinit() {
      id_new();
      id_super();
      id_continue();
   }

   static {
      ntfClinit();
   }

   @EventTarget
   public void id_class(rrLu_1 var1) {
      if (var1.id_class() instanceof rvm_3 var2) {
         if ((cb_3)id_import.id_class[id_byte[1]] == null) {
            return;
         }

         uR_2 var4 = ((cq_3)id_import.id_class[id_byte[2]]).id_implements();
         if (var4.id_protected() == null && var4.id_class() == null) {
            return;
         }

         rrfo_3.id_class(var2.id_break());
         rrfo_3.id_class(((rhz_3)((cb_3)id_import.id_class[id_byte[3]]).id_implements[id_byte[4]]).id_protected);
         var1.id_class(id_protected[0]);
      }
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 667273603;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 595498148922535266L;
   }

   private static void id_continue() {
      id_byte = new short[]{4, 57, 19, 57, 1};
   }

   private static void id_new() {
      id_protected = new boolean[]{true};
   }

   private static void id_super() {
      id_break = new String[]{new String("Anti Shuffler"), new String("Убирает переключение слотов\nантичитом")};
   }
}
