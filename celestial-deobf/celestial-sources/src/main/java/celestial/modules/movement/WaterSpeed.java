// Deobfuscated: rrlJ_2 -> WaterSpeed | Water Speed [Movement] (Celestial Beta 1.16.5)
package celestial.modules.movement;

import celestial.core.Category;
import celestial.core.Module;
import celestial.rrIQ;
import celestial.rrTF;
import celestial.rrld_3;
import celestial.rrlx_3;
import celestial.rrnZ_2;
public class WaterSpeed extends Module implements rrnZ_2 {
   public Object[] id_break;
   private static short[] id_byte;
   private static String[] id_protected;
   private static byte[] id_throws;
   private static boolean[] id_catch;

   public WaterSpeed() {
      super(id_protected[0], id_protected[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_byte[0]]);
      this.id_this();
      String var10003 = id_protected[2];
      String var10004 = id_protected[3];
      String[] var10005 = new String[id_throws[0]];
      var10005[(id_catch[0] ? 1 : 0)] = id_protected[4];
      var10005[(id_catch[1] ? 1 : 0)] = id_protected[5];
      rrIQ var5 = new rrIQ(var10003, var10004, var10005);
      this.id_break[id_byte[1]] = var5;
      this.id_class((rrIQ)this.id_break[id_byte[2]]);
      rrlx_3 var6 = new rrlx_3(this);
      this.id_break[id_byte[3]] = var6;
      rrld_3 var7 = new rrld_3(this);
      this.id_break[id_byte[4]] = var7;
      rrlx_3 var8 = (rrlx_3)this.id_break[id_byte[5]];
      this.id_break[id_byte[6]] = var8;
      ((rrIQ)this.id_break[id_byte[7]]).id_class(id_protected[6], (var1, var2) -> {
         this.id_this();
         if ((rrTF)this.id_break[id_byte[9]] != null && this.aJ_()) {
            ((rrTF)this.id_break[id_byte[10]]).aK_();
         }

         String var3 = (String)var2.getLeft();
         byte var4 = id_throws[1];
         switch (var3.hashCode()) {
            case -1721492669:
               if (var3.equals(id_protected[8])) {
                  var4 = (byte)(id_catch[4] ? 1 : 0);
               }
               break;
            case 1155506348:
               if (var3.equals(id_protected[7])) {
                  var4 = (byte)(id_catch[3] ? 1 : 0);
               }
         }
         rrTF var9 = switch (var4) {
            case 0 -> (rrlx_3)this.id_break[id_byte[11]];
            case 1 -> (rrld_3)this.id_break[id_byte[12]];
            default -> null;
         };
         this.id_break[id_byte[13]] = var9;
         if ((rrTF)this.id_break[id_byte[14]] != null && this.aJ_()) {
            ((rrTF)this.id_break[id_byte[15]]).aI_();
         }
      });
   }

   private static void ntfClinit() {
      id_super();
      id_else();
      id_return();
      id_continue();
   }

   static {
      ntfClinit();
   }

   private void id_this() {
      if (this.id_break == null) {
         this.id_break = new Object[4];
      }
   }

   @Override
   public void id_class() {
      this.id_byte(id_catch[2]);
      this.id_new().id_super();
   }

   @Override
   public void id_class(boolean var1) {
      super.id_class(var1);
      this.id_new().aI_();
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -8560510927816771796L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 536343992;
   }

   @Override
   public void id_throws(boolean var1) {
      super.id_throws(var1);
      this.id_new().aK_();
   }

   private static void id_continue() {
      id_throws = new byte[]{2, -1, 4};
   }

   private static void id_else() {
      id_protected = new String[]{
         new String("Water Speed"),
         new String("Увеличивает скорость в воде"),
         new String("Режим"),
         new String("Funtime"),
         new String("Funtime"),
         new String("Vulcan"),
         new String("change_mode"),
         new String("Funtime"),
         new String("Vulcan")
      };
   }

   public rrTF id_new() {
      this.id_this();
      return (rrTF)this.id_break[id_byte[8]];
   }

   private static void id_return() {
      id_byte = new short[]{1, 0, 0, 1, 2, 1, 3, 0, 3, 3, 3, 1, 2, 3, 3, 3};
   }

   private static void id_super() {
      id_catch = new boolean[]{false, true, false, false, true};
   }
}
