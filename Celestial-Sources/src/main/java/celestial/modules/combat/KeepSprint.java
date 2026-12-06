// Deobfuscated: rrnI_2 -> KeepSprint | Keep Sprint [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.rrFt_1;
import celestial.rrIQ;
public class KeepSprint extends Module {
   private static boolean[] id_byte;
   private static String[] id_protected;
   private static short[] id_throws;
   private static byte[] id_catch;
   public Object[] id_break;

   public KeepSprint() {
      super(id_protected[0], id_protected[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_throws[0]]);
      this.id_this();
      String var10003 = id_protected[2];
      String var10004 = id_protected[3];
      String[] var10005 = new String[id_catch[0]];
      var10005[(id_byte[0] ? 1 : 0)] = id_protected[4];
      var10005[(id_byte[1] ? 1 : 0)] = id_protected[5];
      rrIQ var5 = new rrIQ(var10003, var10004, var10005);
      this.id_break[id_throws[1]] = var5;
      this.id_class((rrIQ)this.id_break[id_throws[2]]);
   }

   private static void ntfClinit() {
      id_else();
      id_continue();
      id_super();
      id_new();
   }

   static {
      ntfClinit();
   }

   private void id_this() {
      if (this.id_break == null) {
         this.id_break = new Object[1];
      }
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 552228411;
   }

   @EventTarget
   public void id_class(rrFt_1 var1) {
      this.id_this();
      String var2 = (String)((rrIQ)this.id_break[id_throws[3]]).id_byte();
      if (var2.equals(id_protected[6])) {
         var1.id_class(id_byte[2]);
      } else if (var2.equals(id_protected[7])) {
         var1.id_break(id_byte[3]);
      }
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 2347592205399617715L;
   }

   private static void id_continue() {
      id_protected = new String[]{
         new String("Keep Sprint"),
         new String("Не дает сбросить спринт при\nударе"),
         new String("Режим"),
         new String("Vanilla"),
         new String("Vanilla"),
         new String("SpookyTime"),
         new String("Vanilla"),
         new String("SpookyTime")
      };
   }

   private static void id_else() {
      id_byte = new boolean[]{false, true, true, true, true};
   }

   private static void id_new() {
      id_catch = new byte[]{2};
   }

   private static void id_super() {
      id_throws = new short[4];
   }
}
