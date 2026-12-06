// Deobfuscated: rrlF_2 -> NoDelay | No Delay [Player] (Celestial Beta 1.16.5)
package celestial.modules.player;

import org.apache.commons.lang3.tuple.Pair;
import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.rrAS;
import celestial.rrAu_1;
import celestial.rrIc_1;
import celestial.rrIk_1;
import celestial.rrIm_1;
import celestial.rrwg_3;

public class NoDelay extends Module {
   private static String[] id_byte;
   private static float[] id_protected;
   private static boolean[] id_throws;
   private static byte[] id_catch;
   public Object[] id_break;
   private static short[] id_private;

   public NoDelay() {
      super(id_byte[0], id_byte[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_private[0]]);
      this.id_public();
      Pair var5 = rrwg_3.id_class(
         new rrIk_1(id_byte[2], id_throws[0]), new rrIm_1(id_byte[3], id_protected[0], id_protected[1], id_protected[2], id_protected[3])
      );
      this.id_break[id_private[1]] = var5;
      Pair var6 = rrwg_3.id_class(
         new rrIk_1(id_byte[4], id_throws[1]), new rrIm_1(id_byte[5], id_protected[4], id_protected[5], id_protected[6], id_protected[7])
      );
      this.id_break[id_private[2]] = var6;
      Setting[] var10001 = new Setting[id_catch[0]];
      byte var10003 = (byte)(id_throws[2] ? 1 : 0);
      String var10006 = id_byte[6];
      rrIk_1[] var10007 = new rrIk_1[id_catch[1]];
      var10007[(id_throws[3] ? 1 : 0)] = (rrIk_1)((Pair)this.id_break[id_private[3]]).getLeft();
      var10007[(id_throws[4] ? 1 : 0)] = (rrIk_1)((Pair)this.id_break[id_private[4]]).getLeft();
      var10001[var10003] = new rrIc_1(var10006, var10007);
      var10001[(id_throws[5] ? 1 : 0)] = (Setting)((Pair)this.id_break[id_private[5]]).getRight();
      var10001[id_catch[2]] = (Setting)((Pair)this.id_break[id_private[6]]).getRight();
      this.id_class(var10001);
   }

   private static void ntfClinit() {
      id_else();
      id_try();
      id_while();
      id_continue();
      id_this();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_catch = new byte[]{3, 2, 2, 2};
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1719108219;
   }

   @EventTarget
   public void id_class(rrAu_1 var1) {
      if (this.id_return()) {
         var1.id_class(this.id_super().intValue());
      }
   }

   @EventTarget
   public void id_class(rrAS var1) {
      if (this.id_new()) {
         var1.id_class(this.id_goto().intValue());
      }
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -2188550246434709538L;
   }

   private Float id_goto() {
      this.id_public();
      return (Float)((rrIm_1)((Pair)this.id_break[id_private[9]]).getRight()).id_byte();
   }

   private static void id_continue() {
      id_protected = new float[]{0.0F, 0.0F, 10.0F, 1.0F, 0.0F, 0.0F, 4.0F, 1.0F};
   }

   private static void id_else() {
      id_throws = new boolean[]{true, false, false, false, true, true};
   }

   private boolean id_new() {
      this.id_public();
      return ((rrIk_1)((Pair)this.id_break[id_private[7]]).getLeft()).id_class();
   }

   private boolean id_return() {
      this.id_public();
      return ((rrIk_1)((Pair)this.id_break[id_private[8]]).getLeft()).id_class();
   }

   private Float id_super() {
      this.id_public();
      return (Float)((rrIm_1)((Pair)this.id_break[id_private[10]]).getRight()).id_byte();
   }

   private static void id_try() {
      id_byte = new String[]{
         new String("No Delay"),
         new String("Убирает задержку на что-либо"),
         new String("Прыжок"),
         new String("Задержка для прыжка"),
         new String("ПКМ"),
         new String("Задержка для ПКМ"),
         new String("Убирать на")
      };
   }

   private static void id_while() {
      id_private = new short[]{3, 0, 1, 0, 1, 0, 1, 0, 1, 0, 1};
   }

   private void id_public() {
      if (this.id_break == null) {
         this.id_break = new Object[2];
      }
   }
}
