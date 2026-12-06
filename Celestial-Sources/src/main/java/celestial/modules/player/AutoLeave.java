// Deobfuscated: rrlW_2 -> AutoLeave | Auto Leave [Player] (Celestial Beta 1.16.5)
package celestial.modules.player;

import java.util.regex.Pattern;
import org.apache.commons.lang3.tuple.Pair;
import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.MinecraftAccessor;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.C_class;
import celestial.C_throws;
import celestial.PI;
import celestial.PK;
import celestial.Pf_1;
import celestial.Po_1;
import celestial.SF;
import celestial.SL;
import celestial.Sl_1;
import celestial.Y;
import celestial.cG_2;
import celestial.cb_3;
import celestial.gm_3;
import celestial.q_1;
import celestial.rVi_1;
import celestial.rgF_2;
import celestial.rgN_2;
import celestial.rqM_2;
import celestial.rqO_2;
import celestial.rrFH;
import celestial.rrIQ;
import celestial.rrIc_1;
import celestial.rrIk_1;
import celestial.rrIm_1;
import celestial.rrIv_1;
import celestial.rrQX;
import celestial.rrfZ_2;
import celestial.rrff_3;
import celestial.rrfp_3;
import celestial.rrfq_3;
import celestial.rrfu_3;
import celestial.rrjv_3;
import celestial.rrqP_2;
import celestial.rrqS_2;
import celestial.rrqr_3;
import celestial.rrtR_2;
import celestial.rrte_3;
import celestial.rrth_3;
import celestial.rrtx_3;
import celestial.rrwg_3;

public class AutoLeave extends Module {
   private static float[] id_byte;
   public Object[] id_break;
   private static byte[] id_protected;
   private static boolean[] id_throws;
   private static short[] id_catch;
   private static String[] id_private;

   private Pair<rVi_1, rVi_1> id_byte(cb_3 var1) {
      this.id_else();
      rrIm_1 var2 = (rrIm_1)((Pair)this.id_break[id_catch[70]]).getRight();
      boolean var3 = var2.id_int();
      double var4 = ((Float)var2.id_byte()).floatValue();

      for (cG_2 var7 : ((gm_3)id_import.id_class[id_catch[71]]).id_continue()) {
         if (rrff_3.id_class(var7)) {
            double var8 = var1.id_implements(var7);
            if (var3 || !(var8 > var4)) {
               rVi_1 var10 = new rgN_2(id_private[30]).id_class(var7.L_());
               rVi_1 var11 = var10.id_case();
               rVi_1 var12 = new rgN_2((int)var8 + "м").id_class(rgF_2.RED);
               var10.id_break(id_private[31]).id_class(var12);
               var11.id_break(id_private[32]).id_class(var12);
               if (!((rrQX)rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_catch[72]]).id_private().id_throws().id_new()) {
                  String var13 = (int)var7.rx() + " " + (int)var7.re() + " " + (int)var7.BO();
                  rVi_1 var14 = new rgN_2(var13).id_class(rgF_2.RED);
                  var10.id_break(id_private[33]).id_class(var14);
                  var11.id_break(id_private[34]).id_class(var14);
               }

               return Pair.of(var10, var11);
            }
         }
      }

      return null;
   }

   public AutoLeave() {
      super(id_private[0], id_private[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_catch[0]]);
      this.id_else();
      Pair var5 = rrwg_3.id_class(new rrIk_1(id_private[2], id_throws[0]), new rrIm_1(id_private[3], id_byte[0], id_byte[1], id_byte[2], id_byte[3]));
      this.id_break[id_catch[1]] = var5;
      Pair var6 = rrwg_3.id_class(
         new rrIk_1(id_private[4], id_throws[1]),
         new rrIm_1(id_private[5], id_byte[4], id_byte[5], id_byte[6], id_byte[7])
            .id_class((var0, var1) -> id_private[43])
            .id_break((var0, var1) -> var1 == var0.id_native() ? id_private[42] : null)
      );
      this.id_break[id_catch[2]] = var6;
      rrIk_1 var7 = new rrIk_1(id_private[6], id_throws[2]);
      this.id_break[id_catch[3]] = var7;
      rrIk_1 var8 = new rrIk_1(id_private[7], id_throws[3]).id_class(() -> {
         this.id_else();
         return !((rrIk_1)this.id_break[id_catch[80]]).id_class() ? id_throws[43] : id_throws[44];
      });
      this.id_break[id_catch[4]] = var8;
      rrIk_1 var9 = new rrIk_1(id_private[8], id_throws[4]).id_class(id_private[9], (var1, var2) -> {
         this.id_else();
         Boolean var7x = id_throws[42];
         this.id_break[id_catch[79]] = var7x;
      });
      this.id_break[id_catch[5]] = var9;
      String var10003 = id_private[10];
      String var10004 = id_private[11];
      String[] var10005 = new String[id_protected[0]];
      var10005[(id_throws[5] ? 1 : 0)] = id_private[12];
      var10005[(id_throws[6] ? 1 : 0)] = id_private[13];
      var10005[id_protected[1]] = id_private[14];
      rrIQ var10 = new rrIQ(var10003, var10004, var10005);
      this.id_break[id_catch[6]] = var10;
      rrIm_1 var11 = new rrIm_1(id_private[15], id_byte[8], id_byte[9], id_byte[10], id_byte[11]).id_class(() -> {
         this.id_else();
         return ((String)((rrIQ)this.id_break[id_catch[78]]).id_byte()).equals(id_private[41]);
      });
      this.id_break[id_catch[7]] = var11;
      rrIv_1 var12 = new rrIv_1(id_private[16], rrte_3.id_class((Pattern)rrtR_2.id_class[id_catch[8]])).id_package().id_class(id_byte[12]).id_class(() -> {
         this.id_else();
         return ((String)((rrIQ)this.id_break[id_catch[77]]).id_byte()).equals(id_private[40]);
      });
      this.id_break[id_catch[9]] = var12;
      Setting[] var10001 = new Setting[id_protected[2]];
      byte var13 = (byte)(id_throws[7] ? 1 : 0);
      String var10006 = id_private[17];
      rrIk_1[] var10007 = new rrIk_1[id_protected[3]];
      var10007[(id_throws[8] ? 1 : 0)] = (rrIk_1)((Pair)this.id_break[id_catch[10]]).getLeft();
      var10007[(id_throws[9] ? 1 : 0)] = (rrIk_1)((Pair)this.id_break[id_catch[11]]).getLeft();
      var10007[id_protected[4]] = (rrIk_1)this.id_break[id_catch[12]];
      var10007[id_protected[5]] = (rrIk_1)this.id_break[id_catch[13]];
      var10007[id_protected[6]] = (rrIk_1)this.id_break[id_catch[14]];
      var10001[var13] = new rrIc_1(var10006, var10007);
      var10001[(id_throws[10] ? 1 : 0)] = (rrIQ)this.id_break[id_catch[15]];
      var10001[id_protected[7]] = (rrIm_1)this.id_break[id_catch[16]];
      var10001[id_protected[8]] = (Setting)((Pair)this.id_break[id_catch[17]]).getRight();
      var10001[id_protected[9]] = (Setting)((Pair)this.id_break[id_catch[18]]).getRight();
      var10001[id_protected[10]] = (rrIv_1)this.id_break[id_catch[19]];
      this.id_class(var10001);
   }

   private static void ntfClinit() {
      id_while();
      id_continue();
      id_this();
      id_public();
      id_super();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_catch = new short[]{
         3,
         0,
         1,
         2,
         3,
         4,
         5,
         6,
         5,
         7,
         0,
         1,
         2,
         3,
         4,
         5,
         6,
         0,
         1,
         7,
         0,
         8,
         1,
         2,
         1,
         4,
         56,
         0,
         57,
         1,
         57,
         2,
         57,
         3,
         57,
         4,
         9,
         4,
         9,
         8,
         9,
         5,
         7,
         57,
         8,
         8,
         6,
         1,
         2,
         1,
         4,
         57,
         1,
         6,
         57,
         1,
         0,
         57,
         5,
         1,
         2,
         1,
         4,
         1,
         0,
         1,
         6,
         0,
         2000,
         0,
         1,
         56,
         0,
         0,
         0,
         1,
         9,
         5,
         5,
         9,
         2
      };
   }

   @EventTarget
   public void id_class(q_1 var1) {
      this.id_else();
      if (var1.id_class() == (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_catch[20]]) {
         if (!this.id_instanceof() || C_throws.id_byte().id_default().id_throws()) {
            Boolean var11 = id_throws[11];
            this.id_break[id_catch[21]] = var11;
            return;
         }

         if (rrfZ_2.id_byte()) {
            return;
         }

         boolean var2 = id_throws[12];
         if ((rrfq_3)rrfp_3.id_class[id_catch[22]] == (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[23]]
            || (rrfq_3)rrfp_3.id_class[id_catch[24]] == (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[25]]) {
            PI var3 = C_throws.id_byte().id_native().id_protected();
            if (var3 != null && !var3.id_class().id_break()) {
               return;
            }

            rqM_2 var4 = ((gm_3)id_import.id_class[id_catch[26]]).E();
            rqO_2 var5 = var4.id_class();
            String var6 = var5.id_break();
            if (var4 != null && var6 != null && (var6.equals(id_private[18]) || var6.equals(id_private[19]))) {
               var2 = id_throws[13];
            }
         }

         C_class var13 = C_throws.id_byte();
         if (((rrIk_1)((Pair)this.id_break[id_catch[27]]).getLeft()).id_class()) {
            Pair var14 = this.id_protected((cb_3)id_import.id_class[id_catch[28]]);
            if (var14 != null) {
               this.id_class(var13, (rVi_1)var14.getLeft(), (rVi_1)var14.getRight());
               return;
            }
         }

         if (((rrIk_1)((Pair)this.id_break[id_catch[29]]).getLeft()).id_class() && !var2) {
            Pair var15 = this.id_byte((cb_3)id_import.id_class[id_catch[30]]);
            if (var15 != null) {
               this.id_class(var13, (rVi_1)var15.getLeft(), (rVi_1)var15.getRight());
               return;
            }
         }

         if (((rrIk_1)this.id_break[id_catch[31]]).id_class()) {
            Pair var16 = this.id_break((cb_3)id_import.id_class[id_catch[32]]);
            if (var16 != null) {
               this.id_class(var13, (rVi_1)var16.getLeft(), (rVi_1)var16.getRight());
               return;
            }
         }

         if (((rrIk_1)this.id_break[id_catch[33]]).id_class()) {
            Pair var17 = this.id_class((cb_3)id_import.id_class[id_catch[34]]);
            if (var17 != null) {
               this.id_class(var13, (rVi_1)var17.getLeft(), (rVi_1)var17.getRight());
               return;
            }
         }

         if (((rrIk_1)this.id_break[id_catch[35]]).id_class()) {
            Pair var18 = this.id_new();
            if (var18 != null && this.id_class(var13, (rVi_1)var18.getLeft(), (rVi_1)var18.getRight())) {
               Boolean var12 = id_throws[14];
               this.id_break[id_catch[36]] = var12;
            }
         }
      }
   }

   private boolean id_class(C_class var1, rVi_1 var2, rVi_1 var3) {
      this.id_else();
      boolean var4 = id_throws[19];
      String var5 = (String)((rrIQ)this.id_break[id_catch[41]]).id_byte();
      byte var6 = id_protected[11];
      switch (var5.hashCode()) {
         case -2144224445:
            if (var5.equals(id_private[21])) {
               var6 = (byte)(id_throws[20] ? 1 : 0);
            }
            break;
         case -1445545794:
            if (var5.equals(id_private[22])) {
               var6 = (byte)(id_throws[21] ? 1 : 0);
            }
            break;
         case 1241731511:
            if (var5.equals(id_private[23])) {
               var6 = id_protected[12];
            }
      }

      switch (var6) {
         case 0:
            rrjv_3.id_class(this.id_case(), var2);
            var4 = id_throws[22];
            break;
         case 1:
            String var7 = ((rrIv_1)this.id_break[id_catch[42]]).id_extends();
            if (var7 == null || var7.isEmpty()) {
               return id_throws[23];
            }

            ((cb_3)id_import.id_class[id_catch[43]]).id_protected(var7);
            var4 = id_throws[24];
            break;
         case 2:
            if (!this.id_class(var1)) {
               return id_throws[25];
            }
      }

      if (!(Boolean)this.id_break[id_catch[44]]) {
         if (!var1.id_break().id_byte() && !var1.id_volatile().id_byte()) {
            rrfZ_2.id_break();
         }

         this.id_class(var3);
      }

      Boolean var12 = id_throws[26];
      this.id_break[id_catch[45]] = var12;
      if (var4) {
         this.id_byte(id_throws[27]);
      }

      return id_throws[28];
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -6191522545172092546L;
   }

   private void id_class(rVi_1 var1) {
      rVi_1 var2 = rrfu_3.id_break(this).id_class(rgF_2.GRAY);
      rVi_1 var3 = var2.id_class(var1.id_case().id_class(rgF_2.GRAY));
      rrfu_3.id_class(var3);
      MinecraftAccessor.a_(var3.id_byte(), id_throws[41]);
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 1764955597;
   }

   @EventTarget
   public void id_class(rrFH var1) {
      this.id_else();
      if (((rrIk_1)this.id_break[id_catch[37]]).id_class() && var1.id_class().equals(id_private[20])) {
         Boolean var6 = id_throws[15];
         this.id_break[id_catch[38]] = var6;
      }
   }

   private Pair<rVi_1, rVi_1> id_class(cb_3 var1) {
      for (rrqr_3 var3 : ((rrQX)rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_catch[74]]).id_private().o().id_new()) {
         if (var3 instanceof rrqP_2 var4
            && var4.id_case().id_class()
            && var4.id_finally().id_byte() == (rrqS_2)rrqS_2.staticFields76a63d849f9636f9a8b567c1e8edd09e[id_catch[75]]) {
            rVi_1 var5 = new rgN_2(id_private[37]).id_class(var4.id_implements().id_case().id_break(id_private[38]));
            return Pair.of(var5, var5);
         }
      }

      return null;
   }

   @Override
   public void id_class(boolean var1) {
      if (!this.id_instanceof()) {
         this.id_byte(id_throws[16]);
      } else {
         super.id_class(var1);
      }
   }

   private boolean id_class(C_class var1) {
      this.id_else();
      SL var2 = var1.id_default();
      float var3 = (Float)((rrIm_1)this.id_break[id_catch[46]]).id_byte();
      if ((rrfq_3)rrfp_3.id_class[id_catch[47]] == (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[48]]
         || (rrfq_3)rrfp_3.id_class[id_catch[49]] == (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[50]]) {
         PI var9 = var1.id_native().id_protected();
         if (var9 == null) {
            return id_throws[29];
         }

         Pf_1 var11 = var9.id_class();
         if (!var11.id_break()) {
            return id_throws[30];
         }

         int var12 = Math.round(var3 * id_byte[13] * id_byte[14]);
         ((cb_3)id_import.id_class[id_catch[51]]).id_case(id_private[24]);
         var2.id_class(new Sl_1(var11.id_class() + var9.id_break(), var12));
         return id_throws[31];
      } else if ((rrfq_3)rrfp_3.id_class[id_catch[52]] == (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[53]]) {
         Po_1 var8 = var1.P().id_break();
         if (var8 == null) {
            return id_throws[32];
         }

         PK var10 = var8.id_break();
         if (!var10.id_break()) {
            return id_throws[33];
         }

         long var6 = Math.round(var3 * id_byte[15]);
         ((cb_3)id_import.id_class[id_catch[54]]).id_case(id_private[25]);
         var2.id_class(new SF(var10.id_class() + var8.id_class(), var6));
         return id_throws[34];
      } else if ((rrfq_3)rrfp_3.id_class[id_catch[55]] == (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[56]]) {
         String var4 = C_throws.id_byte().id_final().id_throws();
         if (var4.isEmpty()) {
            return id_throws[35];
         }

         ((cb_3)id_import.id_class[id_catch[57]]).id_case(id_private[26]);
         long var5 = Math.round(var3 * id_byte[16]);
         var2.id_class(new SF(var4, var5));
         return id_throws[36];
      } else {
         return id_throws[37];
      }
   }

   private Pair<rVi_1, rVi_1> id_break(cb_3 var1) {
      for (rrqr_3 var3 : ((rrQX)rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_catch[73]]).id_private().o().id_new()) {
         if (var3 instanceof rrqP_2 var4 && var4.id_case().id_class()) {
            rVi_1 var5 = new rgN_2(id_private[35]).id_class(var4.id_implements().id_case().id_break(id_private[36]));
            return Pair.of(var5, var5);
         }
      }

      return null;
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_else();
      super.id_throws(var1);
      Boolean var6 = id_throws[17];
      this.id_break[id_catch[39]] = var6;
      Boolean var7 = id_throws[18];
      this.id_break[id_catch[40]] = var7;
   }

   private static void id_continue() {
      id_private = new String[]{
         new String("Auto Leave"),
         new String("Избегает определенных условий"),
         new String("Мало ХП"),
         new String("Количество ХП"),
         new String("Рядом игрок"),
         new String("Дистанция до игрока"),
         new String("Staff в сети"),
         new String("Staff в спеке"),
         new String("Бан в чате"),
         new String("banInChat"),
         new String("Метод лива"),
         new String("Отключение"),
         new String("Отключение"),
         new String("Перезаход"),
         new String("Сообщение"),
         new String("Минут для перезахода"),
         new String("Сообщение для лива (home/rtp)"),
         new String("Ливать если"),
         new String("lobby"),
         new String("spawn"),
         new String("Пункт 4.3.1"),
         new String("Отключение"),
         new String("Сообщение"),
         new String("Перезаход"),
         new String("/hub"),
         new String("/hub"),
         new String("/hub"),
         new String("Перезаход"),
         new String("Режим \"Перезаход\" не работает на этом сервере"),
         new String("У вас мало ХП "),
         new String("Рядом был игрок "),
         new String("\n\nДистанция до игрока: "),
         new String("\n • Дистанция до игрока: "),
         new String("\n\nКоординаты игрока: "),
         new String("\n • Координаты игрока: "),
         new String("Персонал "),
         new String(" в сети"),
         new String("Персонал "),
         new String(" в спеке"),
         new String("Бан в чате"),
         new String("Сообщение"),
         new String("Перезаход"),
         new String("MAX"),
         new String("MAX")
      };
   }

   private void id_else() {
      if (this.id_break == null) {
         this.id_break = new Object[10];
         this.id_break[8] = false;
         this.id_break[9] = false;
      }
   }

   private boolean id_instanceof() {
      this.id_else();
      if (((String)((rrIQ)this.id_break[id_catch[58]]).id_byte()).equals(id_private[27])
         && (rrfq_3)rrfp_3.id_class[id_catch[59]] != (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[60]]
         && (rrfq_3)rrfp_3.id_class[id_catch[61]] != (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[62]]
         && (rrfq_3)rrfp_3.id_class[id_catch[63]] != (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[64]]
         && (rrfq_3)rrfp_3.id_class[id_catch[65]] != (rrfq_3)rrfq_3.staticFields8f8c034c8eef39ccbbc33e665d937d16[id_catch[66]]) {
         String var1 = id_private[28];
         rrfu_3.id_byte(rrfu_3.id_class(this) + var1);
         ((rrth_3)rrth_3.staticFields39e3fc1d50923a0b997a92f976964031[id_catch[67]]).id_class(new rrtx_3(this.id_final(), var1, id_catch[68]));
         this.id_byte(id_throws[38]);
         return id_throws[39];
      } else {
         return id_throws[40];
      }
   }

   private Pair<rVi_1, rVi_1> id_new() {
      this.id_else();
      if ((Boolean)this.id_break[id_catch[76]]) {
         rgN_2 var1 = new rgN_2(id_private[39]);
         return Pair.of(var1, var1);
      } else {
         return null;
      }
   }

   private static void id_super() {
      id_protected = new byte[]{3, 2, 6, 5, 2, 3, 4, 2, 3, 4, 5, -1, 2, 10, 8, 9};
   }

   private static void id_while() {
      id_throws = new boolean[]{
         true,
         false,
         false,
         false,
         false,
         false,
         true,
         false,
         false,
         true,
         true,
         false,
         false,
         true,
         false,
         true,
         false,
         false,
         false,
         false,
         false,
         true,
         true,
         false,
         true,
         false,
         true,
         true,
         true,
         false,
         false,
         true,
         false,
         false,
         true,
         false,
         true,
         false,
         false,
         false,
         true,
         false,
         false,
         true,
         false,
         false,
         false
      };
   }

   private static void id_public() {
      id_byte = new float[]{10.0F, 5.0F, 19.0F, 1.0F, 128.0F, 10.0F, 128.0F, 5.0F, 1.0F, 0.1F, 30.0F, 0.1F, 120.0F, 60.0F, 20.0F, 60000.0F, 60000.0F};
   }

   private Pair<rVi_1, rVi_1> id_protected(cb_3 var1) {
      this.id_else();
      if (var1.Ss() <= (Float)((rrIm_1)((Pair)this.id_break[id_catch[69]]).getRight()).id_byte()) {
         rVi_1 var2 = new rgN_2(id_private[29]).id_class(new rgN_2("(" + (int)var1.Ss() + ")").id_class(rgF_2.RED));
         return Pair.of(var2, var2);
      } else {
         return null;
      }
   }
}
