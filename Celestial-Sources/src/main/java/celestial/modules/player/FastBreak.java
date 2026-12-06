// Deobfuscated: rrlm_3 -> FastBreak | Fast Break [Player] (Celestial Beta 1.16.5)
package celestial.modules.player;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.Aq_1;
import celestial.cb_3;
import celestial.rZM;
import celestial.rZb_1;
import celestial.rfH_2;
import celestial.rpr_3;
import celestial.rrIk_1;
import celestial.rrIm_1;
import celestial.rrLT;
import celestial.rrLZ;
import celestial.rrLp_1;
public class FastBreak extends Module {
   private static boolean[] id_byte;
   public Object[] id_break;
   private static short[] id_protected;
   private static float[] id_throws;
   private static byte[] id_catch;
   private static String[] id_private;

   public FastBreak() {
      super(id_private[0], id_private[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_protected[0]]);
      this.id_else();
      rrIm_1 var5 = new rrIm_1(id_private[2], id_throws[0], id_throws[1], id_throws[2], id_throws[3]);
      this.id_break[id_protected[1]] = var5;
      rrIm_1 var6 = new rrIm_1(id_private[3], id_throws[4], id_throws[5], id_throws[6], id_throws[7]);
      this.id_break[id_protected[2]] = var6;
      rrIk_1 var7 = new rrIk_1(id_private[4], id_byte[0]);
      this.id_break[id_protected[3]] = var7;
      Setting[] var10001 = new Setting[id_catch[0]];
      var10001[(id_byte[1] ? 1 : 0)] = (rrIm_1)this.id_break[id_protected[4]];
      var10001[(id_byte[2] ? 1 : 0)] = (rrIm_1)this.id_break[id_protected[5]];
      var10001[id_catch[1]] = (rrIk_1)this.id_break[id_protected[6]];
      this.id_class(var10001);
   }

   private static void ntfClinit() {
      id_super();
      id_continue();
      id_new();
      id_return();
      id_this();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_catch = new byte[]{3, 2, 3};
   }

   @EventTarget
   public void id_class(rrLZ var1) {
      this.id_else();
      if (var1.id_class() instanceof rZb_1 var2 && var2.id_protected() == rZM.STOP_DESTROY_BLOCK && ((rrIk_1)this.id_break[id_protected[9]]).id_class()) {
         ((Aq_1)((cb_3)id_import.id_class[id_protected[10]]).id_break[id_protected[11]])
            .id_break(new rZb_1(rZM.ABORT_DESTROY_BLOCK, rfH_2.id_protected, rpr_3.UP));
      }
   }

   @EventTarget
   public void id_class(rrLT var1) {
      this.id_else();
      var1.id_break(id_throws[8] - (Float)((rrIm_1)this.id_break[id_protected[7]]).id_byte());
   }

   @EventTarget
   public void id_class(rrLp_1 var1) {
      this.id_else();
      var1.id_class(((Float)((rrIm_1)this.id_break[id_protected[8]]).id_byte()).intValue());
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 905791794530969845L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1341422525;
   }

   private static void id_continue() {
      id_private = new String[]{
         new String("Fast Break"), new String("Позволяет ломать блоки быстрее"), new String("Сила"), new String("Задержка"), new String("Обход Grim")
      };
   }

   private void id_else() {
      if (this.id_break == null) {
         this.id_break = new Object[3];
      }
   }

   private static void id_new() {
      id_protected = new short[]{3, 0, 1, 2, 0, 1, 2, 0, 1, 2, 57, 0};
   }

   private static void id_return() {
      id_throws = new float[]{0.4F, 0.0F, 1.0F, 0.1F, 0.0F, 0.0F, 5.0F, 1.0F, 1.0F};
   }

   private static void id_super() {
      id_byte = new boolean[]{false, false, true};
   }
}
