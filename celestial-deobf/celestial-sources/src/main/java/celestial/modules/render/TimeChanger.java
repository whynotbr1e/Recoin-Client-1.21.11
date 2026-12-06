// Deobfuscated: rrqV_2 -> TimeChanger | Time Changer [Render] (Celestial Beta 1.16.5)
package celestial.modules.render;

import celestial.core.AnimValue;
import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.core.RenderEvent;
import celestial.gm_3;
import celestial.rFp_1;
import celestial.rrIQ;
import celestial.rrLu_1;
public class TimeChanger extends Module {
   public Object[] id_break;
   private static float[] id_byte;
   private static boolean[] id_protected;
   private static String[] id_throws;
   private static byte[] id_catch;
   private static short[] id_private;

   public TimeChanger() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_private[0]]);
      this.id_public();
      String var10003 = id_throws[2];
      String var10004 = id_throws[3];
      String[] var10005 = new String[id_catch[0]];
      var10005[(id_protected[0] ? 1 : 0)] = id_throws[4];
      var10005[(id_protected[1] ? 1 : 0)] = id_throws[5];
      var10005[id_catch[1]] = id_throws[6];
      rrIQ var5 = new rrIQ(var10003, var10004, var10005);
      this.id_break[id_private[1]] = var5;
      AnimValue var6 = new AnimValue(id_byte[0], id_protected[2]);
      this.id_break[id_private[2]] = var6;
      this.id_class((rrIQ)this.id_break[id_private[3]]);
   }

   private static void ntfClinit() {
      id_super();
      id_continue();
      id_else();
      id_new();
      id_this();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_catch = new byte[]{3, 2, -1, 2, 2};
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -3837706352448679390L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1544563248;
   }

   @EventTarget
   public void id_class(RenderEvent var1) {
      this.id_public();
      int var2 = this.id_return();
      ((AnimValue)this.id_break[id_private[4]]).id_break(var2);
      ((gm_3)id_import.id_class[id_private[5]]).id_break((long)((AnimValue)this.id_break[id_private[6]]).id_byte());
   }

   @EventTarget
   public void id_class(rrLu_1 var1) {
      if (var1.id_class() instanceof rFp_1) {
         var1.id_class(id_protected[3]);
      }
   }

   private static void id_continue() {
      id_throws = new String[]{
         new String("Time Changer"),
         new String("Изменяет время суток"),
         new String("Режим"),
         new String("Закат"),
         new String("Закат"),
         new String("День"),
         new String("Ночь"),
         new String("Закат"),
         new String("День"),
         new String("Ночь")
      };
   }

   private static void id_else() {
      id_private = new short[]{2, 0, 1, 0, 1, 56, 1, 0, 13000, 1000, 18000};
   }

   private static void id_new() {
      id_byte = new float[]{0.1F};
   }

   private int id_return() {
      this.id_public();
      String var1 = (String)((rrIQ)this.id_break[id_private[7]]).id_byte();
      byte var2 = id_catch[2];
      switch (var1.hashCode()) {
         case 32171536:
            if (var1.equals(id_throws[8])) {
               var2 = (byte)(id_protected[5] ? 1 : 0);
            }
            break;
         case 32448614:
            if (var1.equals(id_throws[9])) {
               var2 = id_catch[3];
            }
            break;
         case 999936563:
            if (var1.equals(id_throws[7])) {
               var2 = (byte)(id_protected[4] ? 1 : 0);
            }
      }
      return switch (var2) {
         case 0 -> id_private[8];
         case 1 -> id_private[9];
         case 2 -> id_private[10];
         default -> (id_protected[6] ? 1 : 0);
      };
   }

   private static void id_super() {
      id_protected = new boolean[]{false, true, false, true, false, true, false};
   }

   private void id_public() {
      if (this.id_break == null) {
         this.id_break = new Object[2];
      }
   }
}
