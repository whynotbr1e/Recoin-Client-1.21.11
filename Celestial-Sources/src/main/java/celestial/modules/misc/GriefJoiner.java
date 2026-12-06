// Deobfuscated: rrpA_2 -> GriefJoiner | Grief Joiner [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import java.util.regex.Pattern;
import celestial.core.Category;
import celestial.core.Module;
import celestial.rrIv_1;
import celestial.rrfp_3;
import celestial.rrfq_3;
import celestial.rrfu_3;
import celestial.rrpH_2;
import celestial.rrpl_3;
import celestial.rrtR_2;
import celestial.rrte_3;
import celestial.rrth_3;
import celestial.rrtx_3;

public class GriefJoiner extends Module {
   private static short[] id_byte;
   private static byte[] id_protected;
   private static String[] id_throws;
   public Object[] id_break;
   private static boolean[] id_catch;

   public GriefJoiner() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_byte[0]]);
      this.id_goto();
      rrIv_1 var5 = new rrIv_1(id_throws[2], rrte_3.id_class((Pattern)rrtR_2.id_class[id_byte[1]]));
      this.id_break[id_byte[2]] = var5;
      this.id_class((rrIv_1)this.id_break[id_byte[3]]);
      rrpH_2 var6 = new rrpH_2(this);
      this.id_break[id_byte[4]] = var6;
   }

   private static void ntfClinit() {
      id_public();
      id_this();
      id_else();
      id_return();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_throws = new String[]{
         new String("Grief Joiner"), new String("Помогает зайти на гриф сервера\nReallyWorld"), new String("Режим"), new String("Не удалось определить сервер")
      };
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1828892537;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 3654383188304516265L;
   }

   @Override
   public void id_class(boolean var1) {
      this.id_goto();
      if (this.id_continue() && ((rrpl_3)this.id_break[id_byte[5]] == null || ((rrpl_3)this.id_break[id_byte[6]]).aI_())) {
         super.id_class(var1);
      }
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_goto();
      if ((rrpl_3)this.id_break[id_byte[7]] == null || ((rrpl_3)this.id_break[id_byte[8]]).aK_()) {
         super.id_throws(var1);
         Object var6 = null;
         this.id_break[id_byte[9]] = var6;
      }
   }

   private void id_goto() {
      if (this.id_break == null) {
         this.id_break = new Object[3];
      }
   }

   private boolean id_continue() {
      this.id_goto();
      ((rrpH_2)this.id_break[id_byte[10]]).id_class((rrfq_3)rrfp_3.id_class[id_byte[11]]).ifPresentOrElse(var1 -> {
         this.id_goto();
         rrpl_3 var6 = var1;
         this.id_break[id_byte[16]] = var6;
         ((rrpl_3)this.id_break[id_byte[17]]).id_class();
      }, () -> {
         this.id_byte(id_catch[2]);
         String var1 = id_throws[3];
         rrfu_3.id_byte(rrfu_3.id_class(this) + var1);
         ((rrth_3)rrth_3.staticFields39e3fc1d50923a0b997a92f976964031[id_byte[14]]).id_class(new rrtx_3(this.id_final(), var1, id_byte[15]));
      });
      return (rrpl_3)this.id_break[id_byte[12]] != null ? id_catch[0] : id_catch[1];
   }

   private static void id_else() {
      id_byte = new short[]{4, 2, 0, 0, 1, 2, 2, 2, 2, 2, 1, 1, 2, 0, 0, 2000, 2, 2};
   }

   public String id_new() {
      this.id_goto();
      return ((rrIv_1)this.id_break[id_byte[13]]).id_extends();
   }

   private static void id_return() {
      id_protected = new byte[]{3};
   }

   private static void id_public() {
      id_catch = new boolean[]{true, false, false};
   }
}
