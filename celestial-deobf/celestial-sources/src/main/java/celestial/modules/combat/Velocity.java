// Deobfuscated: rrCT -> Velocity | Velocity [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.Module;
import celestial.rrCI;
import celestial.rrCf_1;
import celestial.rrCt_1;
import celestial.rrCw_1;
import celestial.rrIQ;
import celestial.rrTF;
public class Velocity extends Module {
   private static String[] id_byte;
   private static short[] id_protected;
   private static byte[] id_throws;
   public Object[] id_break;
   private static boolean[] id_catch;

   public Velocity() {
      super(id_byte[0], id_byte[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_protected[0]]);
      this.id_continue();
      String var10004 = id_byte[2];
      String var10005 = id_byte[3];
      String[] var10006 = new String[id_throws[0]];
      var10006[(id_catch[0] ? 1 : 0)] = id_byte[4];
      var10006[(id_catch[1] ? 1 : 0)] = id_byte[5];
      var10006[id_throws[1]] = id_byte[6];
      var10006[id_throws[2]] = id_byte[7];
      rrIQ var5 = ((rrIQ)this.id_class(new rrIQ(var10004, var10005, var10006))).id_class(id_byte[8], (var1, var2) -> {
         this.id_continue();
         if ((rrTF)this.id_break[id_protected[9]] != null && this.aJ_()) {
            ((rrTF)this.id_break[id_protected[10]]).aK_();
         }

         String var3 = (String)var2.getLeft();
         byte var4 = id_throws[3];
         switch (var3.hashCode()) {
            case -1618295391:
               if (var3.equals(id_byte[12])) {
                  var4 = id_throws[5];
               }
               break;
            case 2320462:
               if (var3.equals(id_byte[10])) {
                  var4 = (byte)(id_catch[3] ? 1 : 0);
               }
               break;
            case 1897755483:
               if (var3.equals(id_byte[9])) {
                  var4 = (byte)(id_catch[2] ? 1 : 0);
               }
               break;
            case 2029746065:
               if (var3.equals(id_byte[11])) {
                  var4 = id_throws[4];
               }
         }
         rrTF var9x = switch (var4) {
            case 0 -> (rrCf_1)this.id_break[id_protected[11]];
            case 1 -> (rrCI)this.id_break[id_protected[12]];
            case 2 -> (rrCt_1)this.id_break[id_protected[13]];
            case 3 -> (rrCw_1)this.id_break[id_protected[14]];
            default -> null;
         };
         this.id_break[id_protected[15]] = var9x;
         if ((rrTF)this.id_break[id_protected[16]] != null && this.aJ_()) {
            ((rrTF)this.id_break[id_protected[17]]).aI_();
         }
      });
      this.id_break[id_protected[1]] = var5;
      rrCf_1 var6 = new rrCf_1(this);
      this.id_break[id_protected[2]] = var6;
      rrCt_1 var7 = new rrCt_1(this);
      this.id_break[id_protected[3]] = var7;
      rrCI var8 = new rrCI(this);
      this.id_break[id_protected[4]] = var8;
      rrCw_1 var9 = new rrCw_1(this);
      this.id_break[id_protected[5]] = var9;
      rrCf_1 var10 = (rrCf_1)this.id_break[id_protected[6]];
      this.id_break[id_protected[7]] = var10;
   }

   private static void ntfClinit() {
      id_this();
      id_return();
      id_super();
      id_else();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_catch = new boolean[]{false, true, false, true};
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 506948522;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 7729682805662392668L;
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

   private void id_continue() {
      if (this.id_break == null) {
         this.id_break = new Object[6];
      }
   }

   private static void id_else() {
      id_throws = new byte[]{4, 2, 3, -1, 2, 3, 6};
   }

   public rrTF id_new() {
      this.id_continue();
      return (rrTF)this.id_break[id_protected[8]];
   }

   private static void id_return() {
      id_byte = new String[]{
         new String("Velocity"),
         new String("Редактирует ваше откидывание"),
         new String("Режим"),
         new String("Vanilla"),
         new String("Vanilla"),
         new String("Custom"),
         new String("Jump"),
         new String("JumpReset"),
         new String("change_mode"),
         new String("Vanilla"),
         new String("Jump"),
         new String("Custom"),
         new String("JumpReset")
      };
   }

   private static void id_super() {
      id_protected = new short[]{0, 0, 1, 2, 3, 4, 1, 5, 5, 5, 5, 1, 3, 2, 4, 5, 5, 5};
   }
}
