// Deobfuscated: rrnC_2 -> AutoGApple | Auto GApple [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.Qw_1;
import celestial.Y;
import celestial.cb_3;
import celestial.q_1;
import celestial.rdb_3;
import celestial.rdy_3;
import celestial.rpD_2;
import celestial.rrAC;
import celestial.rrAR;
import celestial.rrAm_1;
import celestial.rrIm_1;
import celestial.rrfH_2;
public class AutoGApple extends Module {
   private static String[] id_byte;
   private static float[] id_protected;
   private static short[] id_throws;
   private static byte[] id_catch;
   private static boolean[] id_private;
   public Object[] id_break;

   public AutoGApple() {
      super(id_byte[0], id_byte[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_throws[0]]);
      this.id_new();
      rrIm_1 var5 = new rrIm_1(id_byte[2], id_protected[0], id_protected[1], id_protected[2], id_protected[3]);
      this.id_break[id_throws[1]] = var5;
      this.id_class((rrIm_1)this.id_break[id_throws[2]]);
   }

   private static void ntfClinit() {
      id_super();
      id_continue();
      id_return();
      id_this();
      id_else();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_protected = new float[]{15.0F, 5.0F, 20.0F, 0.5F};
   }

   @EventTarget
   public void id_class(rrAm_1 var1) {
      this.id_new();
      if ((Boolean)this.id_break[id_throws[18]] || (Boolean)this.id_break[id_throws[19]]) {
         var1.id_class(id_private[12]);
      }
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 343223658;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 4834134824521969145L;
   }

   @EventTarget
   public void id_class(rrAR var1) {
      this.id_new();
      if ((Boolean)this.id_break[id_throws[17]]) {
         var1.id_class(id_private[11]);
      }
   }

   @EventTarget
   public void id_class(rrAC var1) {
      this.id_new();
      if (var1.id_break() == (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_throws[15]] && (Boolean)this.id_break[id_throws[16]]) {
         var1.id_class(id_private[10]);
      }
   }

   @EventTarget
   public void id_class(q_1 var1) {
      this.id_new();
      if (var1.id_class() == (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_throws[3]]) {
         Boolean var6 = id_private[0];
         this.id_break[id_throws[4]] = var6;
         if (((cb_3)id_import.id_class[id_throws[5]]).Ss() <= (Float)((rrIm_1)this.id_break[id_throws[6]]).id_byte()) {
            rpD_2 var10000 = ((cb_3)id_import.id_class[id_throws[7]]).sK();
            rdb_3[] var10001 = new rdb_3[id_catch[0]];
            var10001[(id_private[1] ? 1 : 0)] = rdy_3.hy;
            var10001[(id_private[2] ? 1 : 0)] = rdy_3.hp;
            if (!var10000.id_class(var10001)) {
               cb_3 var10 = (cb_3)id_import.id_class[id_throws[8]];
               var10001 = new rdb_3[id_catch[1]];
               var10001[(id_private[3] ? 1 : 0)] = rdy_3.hy;
               var10001[(id_private[4] ? 1 : 0)] = rdy_3.hp;
               if (rrfH_2.id_class(var10, var10001) != null) {
                  ((Qw_1)id_import.id_class[id_throws[9]]).u.id_class(id_private[5]);
                  Boolean var7 = id_private[6];
                  this.id_break[id_throws[10]] = var7;
                  return;
               }
            }
         }

         if ((Boolean)this.id_break[id_throws[11]]) {
            ((Qw_1)id_import.id_class[id_throws[12]]).u.id_class(id_private[7]);
            Boolean var8 = id_private[8];
            this.id_break[id_throws[13]] = var8;
            Boolean var9 = id_private[9];
            this.id_break[id_throws[14]] = var9;
         }
      }
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_new();
      super.id_throws(var1);
      Boolean var6 = id_private[13];
      this.id_break[id_throws[20]] = var6;
      if ((Boolean)this.id_break[id_throws[21]]) {
         if (((Qw_1)id_import.id_class[id_throws[22]]).u.id_protected()) {
            ((Qw_1)id_import.id_class[id_throws[23]]).u.id_class(id_private[14]);
         }

         Boolean var7 = id_private[15];
         this.id_break[id_throws[24]] = var7;
      }
   }

   private static void id_continue() {
      id_byte = new String[]{new String("Auto GApple"), new String("Автоматически ест золотое яблоко\nпри определённом здоровье"), new String("Здоровье")};
   }

   private static void id_else() {
      id_catch = new byte[]{2, 2, 3};
   }

   private void id_new() {
      if (this.id_break == null) {
         this.id_break = new Object[3];
         this.id_break[0] = false;
         this.id_break[1] = false;
      }
   }

   private static void id_return() {
      id_throws = new short[]{0, 2, 2, 0, 1, 57, 2, 57, 57, 20, 0, 0, 20, 0, 1, 0, 0, 0, 0, 1, 1, 0, 20, 20, 0};
   }

   private static void id_super() {
      id_private = new boolean[]{
         false, false, true, false, true, true, true, false, false, true, true, true, true, false, false, false, false, false, true, false
      };
   }
}
