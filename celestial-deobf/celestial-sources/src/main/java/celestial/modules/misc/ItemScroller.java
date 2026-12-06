// Deobfuscated: rrHg_1 -> ItemScroller | Item Scroller [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.Fu_1;
import celestial.Qw_1;
import celestial.rJY;
import celestial.rXa_1;
import celestial.rrIm_1;
import celestial.rrfC_2;
import celestial.rrfw_3;
import celestial.rrns_3;
import celestial.vm_3;
public class ItemScroller extends Module {
   private static float[] id_byte;
   private static short[] id_protected;
   private static String[] id_throws;
   private static boolean[] id_catch;
   private static byte[] id_private;
   public Object[] id_break;

   public ItemScroller() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_protected[0]]);
      this.id_return();
      rrIm_1 var5 = new rrIm_1(id_throws[2], id_byte[0], id_byte[1], id_byte[2], id_byte[3]);
      this.id_break[id_protected[1]] = var5;
      rrfw_3 var6 = new rrfw_3();
      this.id_break[id_protected[2]] = var6;
      this.id_class((rrIm_1)this.id_break[id_protected[3]]);
   }

   private static void ntfClinit() {
      id_super();
      id_new();
      id_else();
      id_this();
      id_continue();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_byte = new float[]{0.0F, 0.0F, 100.0F, 10.0F};
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -9196545789209238788L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 682197849;
   }

   @EventTarget
   public void id_class(rrns_3 var1) {
      this.id_return();
      Fu_1 var2 = var1.id_class();
      rJY var3 = var2.id_int();
      if (var3 != null && var3.id_break()) {
         if (((rrfw_3)this.id_break[id_protected[4]]).id_class(((Float)((rrIm_1)this.id_break[id_protected[5]]).id_byte()).floatValue())) {
            if (vm_3.id_synchronized() && rrfC_2.id_break((id_catch[0] ? 1 : 0))) {
               var2.id_class(var3, var3.id_protected, (id_catch[1] ? 1 : 0), rXa_1.QUICK_MOVE);
            } else if (vm_3.id_else() && rrfC_2.id_break(((Qw_1)id_import.id_class[id_protected[6]]).N.id_int().id_break())) {
               var2.id_class(var3, var3.id_protected, (id_catch[2] ? 1 : 0), rXa_1.THROW);
            }

            ((rrfw_3)this.id_break[id_protected[7]]).id_class();
         }
      }
   }

   private static void id_continue() {
      id_private = new byte[]{2};
   }

   private static void id_else() {
      id_protected = new short[]{4, 0, 1, 0, 1, 0, 20, 1};
   }

   private static void id_new() {
      id_throws = new String[]{new String("Item Scroller"), new String("Позволяет быстро забирать или\nперекладывать предметы"), new String("Задержка")};
   }

   private void id_return() {
      if (this.id_break == null) {
         this.id_break = new Object[2];
      }
   }

   private static void id_super() {
      id_catch = new boolean[]{false, false, true};
   }
}
