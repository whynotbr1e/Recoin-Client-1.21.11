// Deobfuscated: rrnp_3 -> BowSpam | Bow Spam [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.Ax_1;
import celestial.Y;
import celestial.cb_3;
import celestial.q_1;
import celestial.rrIm_1;
public class BowSpam extends Module {
   private static String[] id_byte;
   public Object[] id_break;
   private static boolean[] id_protected;
   private static short[] id_throws;
   private static float[] id_catch;

   public BowSpam() {
      super(id_byte[0], id_byte[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_throws[0]]);
      this.id_else();
      rrIm_1 var5 = new rrIm_1(id_byte[2], id_catch[0], id_catch[1], id_catch[2], id_catch[3]);
      this.id_break[id_throws[1]] = var5;
      this.id_class((rrIm_1)this.id_break[id_throws[2]]);
   }

   private static void ntfClinit() {
      id_return();
      id_super();
      id_this();
      id_new();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_throws = new short[]{0, 0, 0, 0, 57, 0, 55, 57, 57};
   }

   @EventTarget
   public void id_class(q_1 var1) {
      this.id_else();
      if (var1.id_class() == (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_throws[3]]) {
         if (!this.id_continue()) {
            return;
         }

         if (((cb_3)id_import.id_class[id_throws[4]]).Sw() > (Float)((rrIm_1)this.id_break[id_throws[5]]).id_byte()) {
            ((Ax_1)id_import.id_class[id_throws[6]]).id_break((cb_3)id_import.id_class[id_throws[7]]);
         }
      }
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 1327497761723026421L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1071132833;
   }

   private boolean id_continue() {
      return ((cb_3)id_import.id_class[id_throws[8]]).sR();
   }

   private void id_else() {
      if (this.id_break == null) {
         this.id_break = new Object[1];
      }
   }

   private static void id_new() {
      id_catch = new float[]{2.0F, 2.0F, 5.0F, 1.0F};
   }

   private static void id_return() {
      id_protected = new boolean[]{true};
   }

   private static void id_super() {
      id_byte = new String[]{new String("Bow Spam"), new String("Позволяет быстро стрелять из лука"), new String("Задержка")};
   }
}
