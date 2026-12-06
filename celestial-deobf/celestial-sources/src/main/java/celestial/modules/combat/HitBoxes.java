// Deobfuscated: rrnw_3 -> HitBoxes | Hitboxes [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.CheckGroup;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.an_3;
import celestial.cb_3;
import celestial.rrIc_1;
import celestial.rrIm_1;
import celestial.rrff_3;
import celestial.rrnJ_2;
public class HitBoxes extends Module {
   private static byte[] id_byte;
   private static short[] id_protected;
   private static float[] id_throws;
   public Object[] id_break;
   private static boolean[] id_catch;
   private static String[] id_private;

   public HitBoxes() {
      super(id_private[0], id_private[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_protected[0]]);
      this.id_else();
      CheckGroup var5 = new CheckGroup()
         .id_catch(id_catch[0])
         .id_case(id_catch[1])
         .id_throws(id_catch[2])
         .id_implements(id_catch[3])
         .id_byte(id_catch[4])
         .id_protected(id_catch[5])
         .id_class(id_catch[6]);
      this.id_break[id_protected[1]] = var5;
      rrIm_1 var6 = new rrIm_1(id_private[2], id_throws[0], id_throws[1], id_throws[2], id_throws[3]);
      this.id_break[id_protected[2]] = var6;
      Setting[] var10001 = new Setting[id_byte[0]];
      var10001[(id_catch[7] ? 1 : 0)] = new rrIc_1(id_private[3], ((CheckGroup)this.id_break[id_protected[3]]).id_byte());
      var10001[(id_catch[8] ? 1 : 0)] = (rrIm_1)this.id_break[id_protected[4]];
      this.id_class(var10001);
   }

   private static void ntfClinit() {
      id_super();
      id_this();
      id_continue();
      id_return();
      id_new();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_private = new String[]{new String("Hitboxes"), new String("Увеличивает хитбокс у энтити"), new String("Размер"), new String("Выбор целей")};
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -4104110519189998539L;
   }

   private boolean id_class(an_3 var1) {
      this.id_else();
      return var1 == (cb_3)id_import.id_class[id_protected[6]] ? id_catch[9] : rrff_3.id_class(var1, (CheckGroup)this.id_break[id_protected[7]]);
   }

   @EventTarget
   public void id_class(rrnJ_2 var1) {
      this.id_else();
      an_3 var2 = var1.id_class();
      if (this.id_class(var2)) {
         var1.id_class((Float)((rrIm_1)this.id_break[id_protected[5]]).id_byte());
      }
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1016036912;
   }

   private static void id_continue() {
      id_protected = new short[]{0, 0, 1, 0, 1, 1, 57, 0};
   }

   private void id_else() {
      if (this.id_break == null) {
         this.id_break = new Object[2];
      }
   }

   private static void id_new() {
      id_byte = new byte[]{2, 2};
   }

   private static void id_return() {
      id_throws = new float[]{0.2F, 0.1F, 2.0F, 0.1F};
   }

   private static void id_super() {
      id_catch = new boolean[]{true, false, false, false, false, false, true, false, true, false};
   }
}
