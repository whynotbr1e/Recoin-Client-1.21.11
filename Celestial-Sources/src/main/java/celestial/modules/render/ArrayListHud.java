// Deobfuscated: rrqF_2 -> ArrayListHud | Array List [Render] (Celestial Beta 1.16.5)
package celestial.modules.render;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import celestial.core.AnimValue;
import celestial.core.Category;
import celestial.core.ColorHelper;
import celestial.core.EventTarget;
import celestial.core.FontManager;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.Ml_1;
import celestial.OH;
import celestial.Qw_1;
import celestial.lD_2;
import celestial.rrIc_1;
import celestial.rrIk_1;
import celestial.rrIm_1;
import celestial.rrLP;
import celestial.rrQX;
import celestial.rrZF;
import celestial.rrZO;
import celestial.rrfD_2;
import celestial.rrnB_2;
import celestial.rrqA_2;
import celestial.rrqL_2;

public class ArrayListHud extends Module {
   private static float[] id_protected;
   private static String[] id_throws;
   private static boolean[] id_catch;
   public static Object[] id_break;
   private static byte[] id_private;
   private static short[] id_implements;
   public Object[] id_byte;

   public ArrayListHud() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_implements[0]]);
      this.id_continue();
      ArrayList var5 = new ArrayList();
      this.id_byte[id_implements[1]] = var5;
      rrIk_1 var6 = new rrIk_1(id_throws[2], id_catch[0]);
      this.id_byte[id_implements[2]] = var6;
      rrIk_1 var7 = new rrIk_1(id_throws[3], id_catch[1]);
      this.id_byte[id_implements[3]] = var7;
      rrIk_1 var8 = new rrIk_1(id_throws[4], id_catch[2]);
      this.id_byte[id_implements[4]] = var8;
      rrIk_1 var9 = new rrIk_1(id_throws[5], id_catch[3]);
      this.id_byte[id_implements[5]] = var9;
      rrIk_1 var10 = new rrIk_1(id_throws[6], id_catch[4]);
      this.id_byte[id_implements[6]] = var10;
      rrIk_1 var11 = new rrIk_1(id_throws[7], id_catch[5]);
      this.id_byte[id_implements[7]] = var11;
      rrIk_1 var12 = new rrIk_1(id_throws[8], id_catch[6]).id_class(id_throws[9], (var1, var2) -> {
         this.id_continue();
         Boolean var3 = (Boolean)var2.getLeft();
         ((List)this.id_byte[id_implements[47]]).forEach(var1x -> ((rrqA_2)var1x).id_break(var3));
         this.id_else();
      });
      this.id_byte[id_implements[8]] = var12;
      rrIm_1 var13 = new rrIm_1(id_throws[10], id_protected[0], id_protected[1], id_protected[2], id_protected[3]);
      this.id_byte[id_implements[9]] = var13;
      Setting[] var10001 = new Setting[id_private[0]];
      byte var10003 = (byte)(id_catch[7] ? 1 : 0);
      String var10006 = id_throws[11];
      rrIk_1[] var10007 = new rrIk_1[id_private[1]];
      var10007[(id_catch[8] ? 1 : 0)] = (rrIk_1)this.id_byte[id_implements[10]];
      var10007[(id_catch[9] ? 1 : 0)] = (rrIk_1)this.id_byte[id_implements[11]];
      var10007[id_private[2]] = (rrIk_1)this.id_byte[id_implements[12]];
      var10007[id_private[3]] = (rrIk_1)this.id_byte[id_implements[13]];
      var10007[id_private[4]] = (rrIk_1)this.id_byte[id_implements[14]];
      var10001[var10003] = new rrIc_1(var10006, var10007);
      var10001[(id_catch[10] ? 1 : 0)] = (rrIk_1)this.id_byte[id_implements[15]];
      var10001[id_private[5]] = (rrIk_1)this.id_byte[id_implements[16]];
      var10001[id_private[6]] = (rrIm_1)this.id_byte[id_implements[17]];
      this.id_class(var10001);
      ((rrQX)rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_implements[18]]).id_finally().id_class(new OH<>(rrLP.class, var1 -> this.id_class(var1)));
   }

   private static void ntfClinit() {
      id_goto();
      id_this();
      id_public();
      id_new();
      id_super();
      id_return();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_throws = new String[]{
         new String("Array List"),
         new String("Отображает список включенных\nмодулей"),
         new String("Combat"),
         new String("Movement"),
         new String("Render"),
         new String("Player"),
         new String("Util"),
         new String("Свечение"),
         new String("Маленькие буквы"),
         new String("lowercase"),
         new String("Смещение"),
         new String("Категории")
      };
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 1704764733;
   }

   public void id_class(rrLP var1) {
      this.id_continue();

      for (Module var3 : ((rrQX)rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_implements[19]]).id_private().g()) {
         ((List)this.id_byte[id_implements[20]]).add(new rrqA_2(this, var3));
      }

      this.id_else();
   }

   @Override
   public void id_byte(boolean var1) {
      super.id_byte(var1);
      try {
         rrQX client = (rrQX) rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[0];
         if (client != null && client.id_private() != null && client.id_private().g() != null) {
            for (Module mod : client.id_private().g()) {
               if (mod instanceof Hud cui && cui.arrayListToggle != null) {
                  cui.arrayListToggle.id_class(false, false, false);
               }
            }
         }
      } catch (Throwable ignored) {}
   }

   @Override
   public void id_break(boolean var1) {
      super.id_break(var1);
      try {
         rrQX client = (rrQX) rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[0];
         if (client != null && client.id_private() != null && client.id_private().g() != null) {
            for (Module mod : client.id_private().g()) {
               if (mod instanceof Hud cui && cui.arrayListToggle != null) {
                  cui.arrayListToggle.id_class(true, false, false);
               }
            }
         }
      } catch (Throwable ignored) {}
   }

   @EventTarget
   public void id_class(rrnB_2 var1) {
      if (!this.aJ_()) {
         return;
      }
      try {
         rrQX client = (rrQX) rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_implements[19]];
         if (client != null && client.id_private() != null) {
            Hud cui = client.id_private().w();
            if (cui != null && (!cui.aJ_() || (cui.arrayListToggle != null && !cui.arrayListToggle.id_class()))) {
               return;
            }
         }
      } catch (Throwable ignored) {}
      this.id_continue();
      List list = (List) this.id_byte[id_implements[22]];
      if (list == null || list.isEmpty()) {
         try {
            rrQX client = (rrQX) rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_implements[19]];
            if (client != null && client.id_private() != null && client.id_private().g() != null) {
               if (list == null) {
                  list = new ArrayList();
                  this.id_byte[id_implements[22]] = list;
               }
               for (Module var3 : client.id_private().g()) {
                  list.add(new rrqA_2(this, var3));
               }
               this.id_else();
            }
         } catch (Throwable ignored) {}
      }
      if (!((Qw_1)id_import.id_class[id_implements[21]]).R && this.id_byte[id_implements[22]] != null && !((List)this.id_byte[id_implements[22]]).isEmpty()) {
         float var2 = id_protected[4];
         float var3 = (Float)((rrIm_1)this.id_byte[id_implements[23]]).id_byte();
         float var4 = (Float)((rrIm_1)this.id_byte[id_implements[24]]).id_byte() + id_protected[5];
         Ml_1 var5 = var1.id_class();
         float var6 = id_const != null ? id_const.id_volatile() : 640.0F;
         float var10 = var2 / id_protected[6];
         int var12 = ColorHelper.id_class(id_protected[7]);
         ArrayList var13 = new ArrayList();

         for (rrqA_2 var15 : (Iterable<rrqA_2>)(List)this.id_byte[id_implements[25]]) {
            var15.id_class(this.id_class((Module)var15.id_class[id_implements[26]]));
            if (((AnimValue)var15.id_class[id_implements[27]]).id_case()) {
               var13.add(var15);
            }
         }

         var5.id_class();
         if (((rrIk_1)this.id_byte[id_implements[28]]).id_class()) {
            for (rrqA_2 var24 : (Iterable<rrqA_2>)var13) {
               float var8 = (Float)var24.id_class[id_implements[29]];
               float var7 = var6 + id_protected[8] - var8 - var4;
               var7 -= id_protected[9] * var24.id_byte();
               var7 = Math.max(2.0F, Math.min(var7, var6 - var8 - 2.0F));
               int var11 = ColorHelper.id_class(-var3);
               float var9 = var8 + id_protected[10];
               rrfD_2.id_class(var5, var7, var3, var9 + id_protected[11], var2 + id_protected[12], id_private[7], var11);
               var3 += var2 * var24.id_byte();
            }

            var3 = (Float)((rrIm_1)this.id_byte[id_implements[30]]).id_byte();
         }

         rrfD_2.id_throws((lD_2)id_break[id_implements[31]]);
         ((rrZO)id_break[id_implements[32]]).id_break(id_strictfp);

         for (rrqA_2 var25 : (Iterable<rrqA_2>)var13) {
            float var19 = (Float)var25.id_class[id_implements[33]];
            float var17 = var6 + id_protected[13] - var19 - var4;
            var17 -= id_protected[14] * var25.id_byte();
            var17 = Math.max(2.0F, Math.min(var17, var6 - (var19 + id_protected[15]) - 2.0F));
            int var21 = ColorHelper.id_class(-var3);
            float var20 = var19 + id_protected[15];
            rrfD_2.id_class(
               var5, (lD_2)id_break[id_implements[34]], var17, var3, var20, var2, ColorHelper.id_break(rrZF.n_, (int)(id_protected[16] * var25.id_byte()))
            );
            rrfD_2.id_class(var5, (lD_2)id_break[id_implements[35]], var17 + var20, var3, id_protected[17], var2, var12, var21);
            var12 = var21;
            ((rrZO)id_break[id_implements[36]])
               .id_break(
                  var5, id_strictfp, (String)var25.id_class[id_implements[37]], var17 + id_protected[18], var3 + var10, var21, id_catch[11], id_catch[12]
               );
            var3 += var2 * var25.id_byte();
         }

         rrfD_2.id_private((lD_2)id_break[id_implements[38]]);
         ((rrZO)id_break[id_implements[39]]).id_byte(id_strictfp);
         var5.id_break();
      }
   }

   private boolean id_class(Module var1) {
      this.id_continue();
      if (!var1.aJ_()) {
         return id_catch[13];
      }

      switch (((int[])rrqL_2.id_class[id_implements[40]])[var1.id_int().ordinal()]) {
         case 1:
            return ((rrIk_1)this.id_byte[id_implements[41]]).id_class();
         case 2:
            return ((rrIk_1)this.id_byte[id_implements[42]]).id_class();
         case 3:
            if (!((rrIk_1)this.id_byte[id_implements[43]]).id_class()) {
               return false;
            }
            return !(var1 instanceof Hud) && !(var1 instanceof Esp2D) && !(var1 instanceof ArrayListHud);
         case 4:
            return ((rrIk_1)this.id_byte[id_implements[44]]).id_class();
         case 5:
            return ((rrIk_1)this.id_byte[id_implements[45]]).id_class();
         default:
            return id_catch[16];
      }
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -7121994137951204165L;
   }

   private static void id_goto() {
      id_catch = new boolean[]{
         true, true, true, true, true, true, false, false, false, true, true, false, false, false, true, false, false, false, false, true
      };
   }

   private void id_continue() {
      if (this.id_byte == null) {
         this.id_byte = new Object[9];
      }
   }

   private void id_else() {
      this.id_continue();
      ((List)this.id_byte[id_implements[46]]).sort(Comparator.comparingDouble(var0 -> -((rrqA_2)var0).id_protected()));
   }

   private static void id_new() {
      id_protected = new float[]{
         2.0F, 0.0F, 10.0F, 1.0F, 10.0F, 5.0F, 2.5F, 0.0F, 120.0F, 120.0F, 4.0F, 2.0F, 1.0F, 120.0F, 120.0F, 4.0F, 225.0F, 0.5F, 2.0F, 0.4F
      };
   }

   private static void id_return() {
      Object[] var0 = new Object[]{new lD_2(256), FontManager.id_class("montserrat", 13.0F, false), -1.0842022E-19F, 120};
      id_break = var0;
   }

   private static void id_super() {
      id_private = new byte[]{4, 5, 2, 3, 4, 2, 3, 12, 9, 4, 2, 3, 120};
   }

   private static void id_public() {
      id_implements = new short[]{
         2, 0, 1, 2, 3, 4, 5, 6, 7, 8, 1, 2, 3, 4, 5, 7, 6, 8, 0, 0, 0, 20, 0, 8, 8, 0, 0, 1, 6, 3, 8, 0, 1, 3, 0, 0, 1, 2, 0, 1, 0, 1, 2, 3, 4, 5, 0, 0, 256
      };
   }
}
