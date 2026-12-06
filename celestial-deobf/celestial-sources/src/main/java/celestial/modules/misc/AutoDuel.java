// Deobfuscated: rryx_1 -> AutoDuel | Auto Duel [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.rrFK;
import celestial.rrIQ;
import celestial.rrTF;
import celestial.rryA;
import celestial.rryQ;
public class AutoDuel extends Module {
   private static byte[] id_byte;
   private static String[] id_protected;
   private static boolean[] id_throws;
   private static short[] id_catch;
   public Object[] id_break;

   public AutoDuel() {
      super(id_protected[0], id_protected[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_catch[0]]);
      this.id_return();
      String var10003 = id_protected[2];
      String var10004 = id_protected[3];
      String[] var10005 = new String[id_byte[0]];
      var10005[(id_throws[0] ? 1 : 0)] = id_protected[4];
      var10005[(id_throws[1] ? 1 : 0)] = id_protected[5];
      rrIQ var5 = new rrIQ(var10003, var10004, var10005);
      this.id_break[id_catch[1]] = var5;
      this.id_class((rrIQ)this.id_break[id_catch[2]]);
      rryQ var6 = new rryQ(this);
      this.id_break[id_catch[3]] = var6;
      rryA var7 = new rryA(this);
      this.id_break[id_catch[4]] = var7;
      rryQ var8 = (rryQ)this.id_break[id_catch[5]];
      this.id_break[id_catch[6]] = var8;
      ((rrIQ)this.id_break[id_catch[7]]).id_class(id_protected[6], (var1, var2) -> {
         this.id_return();
         if ((rrTF)this.id_break[id_catch[9]] != null && this.aJ_()) {
            ((rrTF)this.id_break[id_catch[10]]).aK_();
         }

         String var3 = (String)var2.getLeft();
         byte var4 = id_byte[1];
         switch (var3.hashCode()) {
            case 935423623:
               if (var3.equals(id_protected[8])) {
                  var4 = (byte)(id_throws[4] ? 1 : 0);
               }
               break;
            case 1155506348:
               if (var3.equals(id_protected[7])) {
                  var4 = (byte)(id_throws[3] ? 1 : 0);
               }
         }
         rrTF var9 = switch (var4) {
            case 0 -> (rryQ)this.id_break[id_catch[11]];
            case 1 -> (rryA)this.id_break[id_catch[12]];
            default -> null;
         };
         this.id_break[id_catch[13]] = var9;
         if ((rrTF)this.id_break[id_catch[14]] != null && this.aJ_()) {
            ((rrTF)this.id_break[id_catch[15]]).aI_();
         }
      });
   }

   private static void ntfClinit() {
      id_this();
      id_else();
      id_super();
      id_continue();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_throws = new boolean[]{false, true, false, false, true};
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 2807325463839614754L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1278666294;
   }

   @EventTarget
   public void id_class(rrFK var1) {
      this.id_byte(id_throws[2]);
   }

   @Override
   public void id_class(boolean var1) {
      if (this.id_new().aI_()) {
         super.id_class(var1);
      }
   }

   @Override
   public void id_throws(boolean var1) {
      if (this.id_new().aK_()) {
         super.id_throws(var1);
      }
   }

   private static void id_continue() {
      id_byte = new byte[]{2, -1, 4};
   }

   private static void id_else() {
      id_protected = new String[]{
         new String("Auto Duel"),
         new String("Автоматически находит дуэли"),
         new String("Сервер"),
         new String("Funtime"),
         new String("Funtime"),
         new String("ReallyWorld"),
         new String("change_mode"),
         new String("Funtime"),
         new String("ReallyWorld")
      };
   }

   public rrTF id_new() {
      this.id_return();
      return (rrTF)this.id_break[id_catch[8]];
   }

   private void id_return() {
      if (this.id_break == null) {
         this.id_break = new Object[4];
      }
   }

   private static void id_super() {
      id_catch = new short[]{4, 0, 0, 1, 2, 1, 3, 0, 3, 3, 3, 1, 2, 3, 3, 3};
   }
}
