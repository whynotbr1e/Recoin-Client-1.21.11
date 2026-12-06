// Deobfuscated: rrHi_1 -> SrpSpoofer | SRP Spoofer [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.Aq_1;
import celestial.Y;
import celestial.cb_3;
import celestial.q_1;
import celestial.rZN;
import celestial.rZQ;
import celestial.rrLZ;
import celestial.rrfu_3;
import celestial.rrtQ_2;
import celestial.rrth_3;
public class SrpSpoofer extends Module {
   private static String[] id_byte;
   private static boolean[] id_protected;
   public Object[] id_break;
   private static short[] id_throws;

   public SrpSpoofer() {
      super(id_byte[0], id_byte[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_throws[0]]);
      this.id_new();
   }

   private static void ntfClinit() {
      id_super();
      id_this();
      id_else();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_byte = new String[]{
         new String("SRP Spoofer"), new String("Убирает ресурспак на серверах\nгде это запрещено"), new String("Ресурспак успешно подменён")
      };
   }

   @EventTarget
   public void id_class(rrLZ var1) {
      this.id_new();
      if (var1.id_class() instanceof rZQ var2 && var2.id_break() == rZN.DECLINED) {
         var2.id_class(rZN.ACCEPTED);
         Boolean var8 = id_protected[0];
         this.id_break[id_throws[1]] = var8;
      }
   }

   @EventTarget
   public void id_class(q_1 var1) {
      this.id_new();
      if (var1.id_class() == (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_throws[2]] && (Boolean)this.id_break[id_throws[3]]) {
         this.id_return();
         this.id_continue();
         Boolean var6 = id_protected[1];
         this.id_break[id_throws[4]] = var6;
      }
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 283642576;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 7349062650280530281L;
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_new();
      super.id_throws(var1);
      Boolean var6 = id_protected[2];
      this.id_break[id_throws[5]] = var6;
   }

   private void id_continue() {
      String var1 = id_byte[2];
      rrfu_3.id_byte(rrfu_3.id_class(this) + var1);
      ((rrth_3)rrth_3.staticFields39e3fc1d50923a0b997a92f976964031[id_throws[8]]).id_class(new rrtQ_2(this.id_final(), var1, id_throws[9]));
   }

   private static void id_else() {
      id_throws = new short[]{4, 0, 0, 0, 0, 0, 57, 0, 0, 3000};
   }

   private void id_new() {
      if (this.id_break == null) {
         this.id_break = new Object[1];
         this.id_break[0] = false;
      }
   }

   private void id_return() {
      ((Aq_1)((cb_3)id_import.id_class[id_throws[6]]).id_break[id_throws[7]]).id_class(rZN.SUCCESSFULLY_LOADED);
   }

   private static void id_super() {
      id_protected = new boolean[]{true, false, false, true, false, false};
   }
}
