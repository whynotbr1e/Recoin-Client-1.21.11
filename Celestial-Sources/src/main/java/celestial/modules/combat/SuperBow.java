// Deobfuscated: rrnf_3 -> SuperBow | Super Bow [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.Aq_1;
import celestial.cb_3;
import celestial.rZM;
import celestial.rZb_1;
import celestial.rZh_1;
import celestial.rmD_2;
import celestial.rmU_2;
import celestial.rrIm_1;
import celestial.rrLZ;
public class SuperBow extends Module {
   public Object[] id_break;
   private static short[] id_byte;
   private static double[] id_protected;
   private static String[] id_throws;
   private static float[] id_catch;
   private static boolean[] id_private;

   public SuperBow() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_byte[0]]);
      this.id_continue();
      rrIm_1 var5 = new rrIm_1(id_throws[2], id_catch[0], id_catch[1], id_catch[2], id_catch[3]);
      this.id_break[id_byte[1]] = var5;
      this.id_class((rrIm_1)this.id_break[id_byte[2]]);
   }

   private static void ntfClinit() {
      id_new();
      id_return();
      id_super();
      id_this();
      id_else();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_catch = new float[]{50.0F, 10.0F, 100.0F, 10.0F};
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -461325330508360598L;
   }

   @EventTarget
   public void id_class(rrLZ var1) {
      this.id_continue();
      if (var1.id_class() instanceof rZb_1 var2) {
         if (var2.id_protected() != rZM.RELEASE_USE_ITEM || !((cb_3)id_import.id_class[id_byte[3]]).sR()) {
            return;
         }

         ((Aq_1)((cb_3)id_import.id_class[id_byte[4]]).id_break[id_byte[5]]).id_class(new rmD_2((cb_3)id_import.id_class[id_byte[6]], rmU_2.START_SPRINTING));

         for (int var4 = (id_private[0] ? 1 : 0); var4 < ((Float)((rrIm_1)this.id_break[id_byte[7]]).id_byte()).intValue(); var4++) {
            this.id_class(((cb_3)id_import.id_class[id_byte[8]]).re() + id_protected[0], id_private[1]);
            this.id_class(((cb_3)id_import.id_class[id_byte[9]]).re() - id_protected[1], id_private[2]);
         }
      }
   }

   private void id_class(double var1, boolean var3) {
      ((Aq_1)((cb_3)id_import.id_class[id_byte[10]]).id_break[id_byte[11]])
         .id_class(new rZh_1(((cb_3)id_import.id_class[id_byte[12]]).rx(), var1, ((cb_3)id_import.id_class[id_byte[13]]).BO(), var3));
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 979963855;
   }

   private void id_continue() {
      if (this.id_break == null) {
         this.id_break = new Object[1];
      }
   }

   private static void id_else() {
      id_protected = new double[]{1.0E-10, 1.0E-10};
   }

   private static void id_new() {
      id_private = new boolean[]{false, false, true, true};
   }

   private static void id_return() {
      id_throws = new String[]{new String("Super Bow"), new String("Увеличивает урон с лука"), new String("Сила выстрела")};
   }

   private static void id_super() {
      id_byte = new short[]{0, 0, 0, 57, 57, 0, 57, 0, 57, 57, 57, 0, 57, 57};
   }
}
