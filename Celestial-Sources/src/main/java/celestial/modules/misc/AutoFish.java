// Deobfuscated: rrHm_1 -> AutoFish | Auto Fish [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.Ax_1;
import celestial.Ph_1;
import celestial.Y;
import celestial.an_3;
import celestial.cb_3;
import celestial.q_1;
import celestial.rdy_3;
import celestial.rhp_3;
import celestial.rpm_3;
import celestial.rrfH_2;
import celestial.ryZ_2;
public class AutoFish extends Module {
   private static String[] id_byte;
   private static float[] id_protected;
   private static byte[] id_throws;
   private static boolean[] id_catch;
   public Object[] id_break;
   private static short[] id_private;

   private void id_byte(rpm_3 var1) {
      this.id_this();
      if (this.id_return()) {
         if (!(Boolean)this.id_break[id_private[3]]
            && (rhp_3)((cb_3)id_import.id_class[id_private[4]]).id_implements[id_private[5]] != null
            && ((rhp_3)((cb_3)id_import.id_class[id_private[6]]).id_implements[id_private[7]]).id_implements()) {
            this.id_class(var1);
            Boolean var6 = id_catch[0];
            this.id_break[id_private[8]] = var6;
         }
      }
   }

   public AutoFish() {
      super(id_byte[0], id_byte[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_private[0]]);
      this.id_this();
   }

   private static void ntfClinit() {
      id_continue();
      id_public();
      id_else();
      id_super();
      id_new();
   }

   static {
      ntfClinit();
   }

   private void id_this() {
      if (this.id_break == null) {
         this.id_break = new Object[2];
         this.id_break[0] = false;
         this.id_break[1] = 0;
      }
   }

   private void id_class(rpm_3 var1) {
      ryZ_2 var2 = ((Ax_1)id_import.id_class[id_private[13]]).id_class(var1);
      if (var2 == ryZ_2.SUCCESS) {
         ((cb_3)id_import.id_class[id_private[14]]).id_class(var1);
      }
   }

   @EventTarget
   public void id_class(q_1 var1) {
      if (var1.id_class() == (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_private[1]]) {
         rpm_3 var2 = rrfH_2.id_class((cb_3)id_import.id_class[id_private[2]], rdy_3.Xd);
         if (var2 != null) {
            this.id_byte(var2);
            this.id_break(var2);
         }
      }
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 3974042643107681316L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -693866113;
   }

   private void id_break(rpm_3 var1) {
      this.id_this();
      if (this.id_return()) {
         if ((Boolean)this.id_break[id_private[9]]) {
            Integer var6 = (Integer)this.id_break[id_private[10]] + (id_catch[1] ? 1 : 0);
            this.id_break[id_private[11]] = var6;
            if ((Integer)this.id_break[id_private[12]] >= id_throws[0]) {
               this.id_class(var1);
               this.id_goto();
            }
         }
      }
   }

   @Override
   public void id_throws(boolean var1) {
      super.id_throws(var1);
      this.id_goto();
   }

   private void id_goto() {
      this.id_this();
      Integer var5 = Integer.valueOf((id_catch[5] ? 1 : 0));
      this.id_break[id_private[16]] = var5;
      Boolean var6 = id_catch[6];
      this.id_break[id_private[17]] = var6;
   }

   private static void id_continue() {
      id_catch = new boolean[]{true, true, false, false, true, false, false, false, false, true, false};
   }

   private static void id_else() {
      id_private = new short[]{4, 0, 57, 0, 57, 29, 57, 29, 0, 0, 1, 1, 1, 55, 57, 57, 1, 0};
   }

   private static void id_new() {
      id_throws = new byte[]{5, 2};
   }

   private boolean id_return() {
      an_3 var1 = Ph_1.id_class(((cb_3)id_import.id_class[id_private[15]]).rO(), id_protected[0], id_catch[2], null);
      return var1 != null ? id_catch[3] : id_catch[4];
   }

   private static void id_super() {
      id_protected = new float[]{20.0F};
   }

   private static void id_public() {
      id_byte = new String[]{new String("Auto Fish"), new String("Автоматически ловит рыбу за вас")};
   }
}
