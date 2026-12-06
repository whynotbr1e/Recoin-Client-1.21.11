// Deobfuscated: rrll_3 -> Popka | Popka [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.Y;
import celestial.cb_3;
import celestial.q_1;
import celestial.rrAG;
public class Popka extends Module {
   private static short[] id_byte;
   private static String[] id_protected;
   private static boolean[] id_throws;
   public Object[] id_break;
   private static byte[] id_catch;

   public Popka() {
      super(id_protected[0], id_protected[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_byte[0]]);
      this.id_this();
   }

   private static void ntfClinit() {
      id_new();
      id_super();
      id_continue();
      id_else();
   }

   static {
      ntfClinit();
   }

   private void id_this() {
      if (this.id_break == null) {
         this.id_break = new Object[2];
         this.id_break[0] = 0;
         this.id_break[1] = false;
      }
   }

   @EventTarget
   public void id_class(rrAG var1) {
      this.id_this();
      Integer var6 = Integer.valueOf(id_catch[0]);
      this.id_break[id_byte[1]] = var6;
      Boolean var7 = id_throws[0];
      this.id_break[id_byte[2]] = var7;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -7296016987662541885L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 1135209048;
   }

   @EventTarget
   public void id_class(q_1 var1) {
      this.id_this();
      if (var1.id_class() == (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_byte[3]] && (Boolean)this.id_break[id_byte[4]]) {
         ((cb_3)id_import.id_class[id_byte[5]]).id_protected(id_protected[2]);
         Boolean var6 = id_throws[1];
         this.id_break[id_byte[6]] = var6;
      }
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_this();
      super.id_throws(var1);
      Integer var6 = Integer.valueOf((id_throws[2] ? 1 : 0));
      this.id_break[id_byte[7]] = var6;
      Boolean var7 = id_throws[3];
      this.id_break[id_byte[8]] = var7;
   }

   private static void id_continue() {
      id_byte = new short[]{0, 0, 1, 0, 1, 57, 1, 0, 1};
   }

   private static void id_else() {
      id_catch = new byte[]{5, 2};
   }

   private static void id_new() {
      id_throws = new boolean[]{true, false, false, false, false, false, true, false};
   }

   private static void id_super() {
      id_protected = new String[]{new String("Popka"), new String(":D"), new String("/warp huhu")};
   }
}
