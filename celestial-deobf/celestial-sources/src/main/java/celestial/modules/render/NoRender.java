// Deobfuscated: rrqt_3 -> NoRender | No Render [Render] (Celestial Beta 1.16.5)
package celestial.modules.render;

import celestial.core.Category;
import celestial.core.Module;
import celestial.aI_2;
import celestial.an_3;
import celestial.cb_3;
import celestial.rrIc_1;
import celestial.rrIk_1;
import celestial.yX_2;
public class NoRender extends Module {
   private static boolean[] id_byte;
   private static byte[] id_protected;
   private static String[] id_throws;
   private static short[] id_catch;
   public Object[] id_break;

   public NoRender() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_catch[0]]);
      this.id_try();
      rrIk_1 var5 = new rrIk_1(id_throws[2], id_byte[0]);
      this.id_break[id_catch[1]] = var5;
      rrIk_1 var6 = new rrIk_1(id_throws[3], id_byte[1]);
      this.id_break[id_catch[2]] = var6;
      rrIk_1 var7 = new rrIk_1(id_throws[4], id_byte[2]);
      this.id_break[id_catch[3]] = var7;
      rrIk_1 var8 = new rrIk_1(id_throws[5], id_byte[3]);
      this.id_break[id_catch[4]] = var8;
      rrIk_1 var9 = new rrIk_1(id_throws[6], id_byte[4]);
      this.id_break[id_catch[5]] = var9;
      rrIk_1 var10 = new rrIk_1(id_throws[7], id_byte[5]).id_class(id_throws[8], (var1, var2) -> {
         if (this.aJ_()) {
            ((yX_2)id_import.id_class[id_catch[22]]).id_throws();
         }
      });
      this.id_break[id_catch[6]] = var10;
      String var10003 = id_throws[9];
      rrIk_1[] var10004 = new rrIk_1[id_protected[0]];
      var10004[(id_byte[6] ? 1 : 0)] = (rrIk_1)this.id_break[id_catch[7]];
      var10004[(id_byte[7] ? 1 : 0)] = (rrIk_1)this.id_break[id_catch[8]];
      var10004[id_protected[1]] = (rrIk_1)this.id_break[id_catch[9]];
      var10004[id_protected[2]] = (rrIk_1)this.id_break[id_catch[10]];
      var10004[id_protected[3]] = (rrIk_1)this.id_break[id_catch[11]];
      var10004[id_protected[4]] = (rrIk_1)this.id_break[id_catch[12]];
      this.id_class(new rrIc_1(var10003, var10004));
   }

   private static void ntfClinit() {
      id_return();
      id_public();
      id_while();
      id_goto();
   }

   static {
      ntfClinit();
   }

   public boolean id_this() {
      this.id_try();
      return this.id_class((rrIk_1)this.id_break[id_catch[17]]);
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 7071295023097068412L;
   }

   public boolean id_class(rrIk_1 var1) {
      return this.aJ_() && var1.id_class() ? id_byte[8] : id_byte[9];
   }

   public boolean id_class(an_3 var1) {
      this.id_try();
      if (var1 == (cb_3)id_import.id_class[id_catch[18]]) {
         return id_byte[10];
      } else {
         return var1.BC() == aI_2.rM && !this.id_class((rrIk_1)this.id_break[id_catch[19]]) ? id_byte[12] : id_byte[11];
      }
   }

   @Override
   public void id_class(boolean var1) {
      super.id_class(var1);
      ((yX_2)id_import.id_class[id_catch[20]]).id_throws();
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -439821392;
   }

   @Override
   public void id_throws(boolean var1) {
      super.id_throws(var1);
      ((yX_2)id_import.id_class[id_catch[21]]).id_throws();
   }

   private static void id_goto() {
      id_protected = new byte[]{6, 2, 3, 4, 5, 6};
   }

   public boolean id_continue() {
      this.id_try();
      return this.id_class((rrIk_1)this.id_break[id_catch[15]]);
   }

   public boolean id_else() {
      this.id_try();
      return this.id_class((rrIk_1)this.id_break[id_catch[16]]);
   }

   public boolean id_new() {
      this.id_try();
      return this.id_class((rrIk_1)this.id_break[id_catch[14]]);
   }

   private static void id_return() {
      id_byte = new boolean[]{true, false, false, false, false, false, false, true, false, true, true, true, false};
   }

   public boolean id_super() {
      this.id_try();
      return this.id_class((rrIk_1)this.id_break[id_catch[13]]);
   }

   private void id_try() {
      if (this.id_break == null) {
         this.id_break = new Object[6];
      }
   }

   private static void id_while() {
      id_catch = new short[]{2, 0, 1, 2, 3, 4, 5, 0, 1, 2, 4, 3, 5, 0, 2, 3, 5, 4, 57, 1, 8, 8, 8};
   }

   private static void id_public() {
      id_throws = new String[]{
         new String("No Render"),
         new String("Убирает некоторые элементы\nигры"),
         new String("Эффект тотема"),
         new String("Игроков"),
         new String("Заголовки"),
         new String("Босс бар"),
         new String("Скорборд"),
         new String("Лаву/Воду"),
         new String("fluids"),
         new String("Убирать")
      };
   }
}
