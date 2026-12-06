// Deobfuscated: rrnV_2 -> TriggerBot | Trigger Bot [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import java.util.List;
import celestial.core.Category;
import celestial.core.CheckGroup;
import celestial.core.EventTarget;
import celestial.core.GroupSetting;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.Aq_1;
import celestial.Ax_1;
import celestial.C_throws;
import celestial.Y;
import celestial.an_3;
import celestial.cb_3;
import celestial.gm_3;
import celestial.iB_2;
import celestial.iM_2;
import celestial.q_1;
import celestial.rLD;
import celestial.rSY;
import celestial.rfo_3;
import celestial.rhx_3;
import celestial.rjG_2;
import celestial.rmD_2;
import celestial.rmU_2;
import celestial.rqr_3;
import celestial.rrAF;
import celestial.rrAS;
import celestial.rrIQ;
import celestial.rrIc_1;
import celestial.rrIk_1;
import celestial.rrQX;
import celestial.rrff_3;
import celestial.rrfo_3;
import celestial.rrnL_2;
import celestial.rrvy_1;
import celestial.vm_3;

public class TriggerBot extends Module implements rrnL_2 {
   private static float[] id_protected;
   private static byte[] id_throws;
   private static boolean[] id_catch;
   public static Object[] id_break;
   private static short[] id_private;
   private static long[] id_implements;
   public Object[] id_byte;
   private static String[] id_finally;
   private static double[] id_extends;

   private void id_char() {
      if (this.id_byte == null) {
         this.id_byte = new Object[18];
         this.id_byte[9] = 0L;
         this.id_byte[10] = false;
         this.id_byte[11] = 0L;
         this.id_byte[12] = 0;
         this.id_byte[13] = 0;
         this.id_byte[14] = 0;
         this.id_byte[15] = 0;
         this.id_byte[16] = false;
         this.id_byte[17] = 0.0F;
      }
   }

   private void id_byte(iB_2 var1) {
      this.id_char();
      if (var1 != null) {
         iB_2 var6 = var1;
         this.id_byte[id_private[121]] = var6;
         Long var7 = System.currentTimeMillis();
         this.id_byte[id_private[122]] = var7;
      }

      iB_2 var8 = var1;
      this.id_byte[id_private[123]] = var8;
   }

   private static void id_long() {
      id_implements = new long[]{1000L, 0L, 0L};
   }

   private static void id_float() {
      id_catch = new boolean[]{
         true,
         true,
         false,
         false,
         false,
         false,
         true,
         false,
         true,
         true,
         false,
         false,
         false,
         true,
         false,
         true,
         false,
         true,
         true,
         false,
         true,
         false,
         true,
         false,
         false,
         true,
         true,
         false,
         true,
         true,
         true,
         false,
         false,
         false,
         false,
         true,
         false,
         false,
         true,
         true,
         true,
         false,
         true,
         true,
         true,
         false,
         false,
         true,
         false,
         true,
         true,
         false,
         false,
         false,
         false,
         false,
         true,
         false,
         true,
         false,
         true,
         true,
         true,
         false,
         true,
         false,
         true,
         false,
         false,
         true,
         false,
         true,
         false,
         true,
         false,
         true,
         false,
         true,
         false,
         true,
         true,
         false,
         false,
         false,
         true,
         false,
         true,
         true,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         false,
         true
      };
   }

   public TriggerBot() {
      super(id_finally[0], id_finally[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_private[0]]);
      this.id_char();
      CheckGroup var5 = new CheckGroup()
         .id_catch(id_catch[0])
         .id_case(id_catch[1])
         .id_throws(id_catch[2])
         .id_implements(id_catch[3])
         .id_byte(id_catch[4])
         .id_protected(id_catch[5])
         .id_class(id_catch[6]);
      this.id_byte[id_private[1]] = var5;
      String var10003 = id_finally[2];
      String var10004 = id_finally[3];
      String[] var10005 = new String[id_throws[0]];
      var10005[(id_catch[7] ? 1 : 0)] = id_finally[4];
      var10005[(id_catch[8] ? 1 : 0)] = id_finally[5];
      rrIQ var6 = new rrIQ(var10003, var10004, var10005).id_class(id_finally[6], (var1, var2) -> {
         this.id_char();
         Integer var7x = Integer.valueOf((id_catch[93] ? 1 : 0));
         this.id_byte[id_private[132]] = var7x;
         Integer var8x = Integer.valueOf((id_catch[94] ? 1 : 0));
         this.id_byte[id_private[133]] = var8x;
         Integer var9x = Integer.valueOf((id_catch[95] ? 1 : 0));
         this.id_byte[id_private[134]] = var9x;
         Boolean var10x = id_catch[96];
         this.id_byte[id_private[135]] = var10x;
         Float var11x = id_protected[9];
         this.id_byte[id_private[136]] = var11x;
      });
      this.id_byte[id_private[2]] = var6;
      rrIk_1 var7 = new rrIk_1(id_finally[7], id_catch[9]);
      this.id_byte[id_private[3]] = var7;
      rrIk_1 var8 = new rrIk_1(id_finally[8], id_catch[10]);
      this.id_byte[id_private[4]] = var8;
      rrIk_1 var9 = new rrIk_1(id_finally[9], id_catch[11]);
      this.id_byte[id_private[5]] = var9;
      rrIk_1 var10 = new rrIk_1(id_finally[10], id_catch[12]).id_class(() -> {
         this.id_char();
         return ((rrIk_1)this.id_byte[id_private[131]]).id_class();
      });
      this.id_byte[id_private[6]] = var10;
      rrIk_1 var11 = new rrIk_1(id_finally[11], id_catch[13]);
      this.id_byte[id_private[7]] = var11;
      Float var12 = id_protected[0];
      this.id_byte[id_private[8]] = var12;
      Setting[] var10001 = new Setting[id_throws[1]];
      byte var13 = (byte)(id_catch[14] ? 1 : 0);
      String var10006 = id_finally[12];
      Setting[] var10007 = new Setting[(id_catch[15] ? 1 : 0)];
      var10007[(id_catch[16] ? 1 : 0)] = new rrIc_1(id_finally[13], ((CheckGroup)this.id_byte[id_private[9]]).id_byte());
      var10001[var13] = new GroupSetting(var10006, var10007);
      byte var14 = (byte)(id_catch[17] ? 1 : 0);
      var10006 = id_finally[14];
      var10007 = new Setting[(id_catch[18] ? 1 : 0)];
      var10007[(id_catch[19] ? 1 : 0)] = (rrIQ)this.id_byte[id_private[10]];
      var10001[var14] = new GroupSetting(var10006, var10007);
      byte var15 = id_throws[2];
      var10006 = id_finally[15];
      var10007 = new Setting[(id_catch[20] ? 1 : 0)];
      byte var10009 = (byte)(id_catch[21] ? 1 : 0);
      String var10012 = id_finally[16];
      rrIk_1[] var10013 = new rrIk_1[(id_catch[22] ? 1 : 0)];
      var10013[(id_catch[23] ? 1 : 0)] = (rrIk_1)this.id_byte[id_private[11]];
      var10007[var10009] = new rrIc_1(var10012, var10013);
      var10001[var15] = new GroupSetting(var10006, var10007);
      byte var16 = id_throws[3];
      var10006 = id_finally[17];
      var10007 = new Setting[id_throws[4]];
      var10007[(id_catch[24] ? 1 : 0)] = (rrIk_1)this.id_byte[id_private[12]];
      var10007[(id_catch[25] ? 1 : 0)] = (rrIk_1)this.id_byte[id_private[13]];
      var10007[id_throws[5]] = (rrIk_1)this.id_byte[id_private[14]];
      var10001[var16] = new GroupSetting(var10006, var10007);
      byte var17 = id_throws[6];
      var10006 = id_finally[18];
      var10007 = new Setting[(id_catch[26] ? 1 : 0)];
      var10007[(id_catch[27] ? 1 : 0)] = (rrIk_1)this.id_byte[id_private[15]];
      var10001[var17] = new GroupSetting(var10006, var10007);
      this.id_class(var10001);
   }

   private static void ntfClinit() {
      id_float();
      id_interface();
      id_long();
      id_import();
      id_instanceof();
      id_void();
      id_static();
      id_abstract();
   }

   static {
      ntfClinit();
   }

   public Y id_this() {
      return (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_private[124]];
   }

   private static void id_interface() {
      id_finally = new String[]{
         new String("Trigger Bot"),
         new String("Автоматически бьет существо\nесли оно на прицеле"),
         new String("Обход спринта"),
         new String("Funtime"),
         new String("Funtime"),
         new String("Legit"),
         new String("change_mode"),
         new String("Только криты"),
         new String("Останавливать при\nиспользовании предмета"),
         new String("Останавливать при\nоткрытом контейнере"),
         new String("Только с пробелом"),
         new String("Таргет-HUD"),
         new String("Цели"),
         new String("Выбор"),
         new String("Обходы"),
         new String("Визуалы"),
         new String("Отображать"),
         new String("Удары"),
         new String("Криты"),
         new String("Legit"),
         new String("Legit"),
         new String("Legit")
      };
   }

   public boolean id_class(an_3 var1) {
      this.id_char();
      if (var1 == ((cb_3)id_import.id_class[id_private[113]]).ra()) {
         return id_catch[89];
      } else if (var1 == (cb_3)id_import.id_class[id_private[114]]) {
         return id_catch[90];
      } else if (var1 instanceof rSY) {
         return id_catch[91];
      } else {
         return !var1.Pu() ? id_catch[92] : rrff_3.id_class(var1, (CheckGroup)this.id_byte[id_private[115]]);
      }
   }

   public boolean id_class(float var1, int var2, boolean var3, boolean var4, int var5) {
      this.id_char();
      if (this.id_new() == null) {
         return id_catch[52];
      }

      if (((rrIk_1)this.id_byte[id_private[58]]).id_class() && ((cb_3)id_import.id_class[id_private[59]]).sL()) {
         return id_catch[53];
      }

      if (!((rrIk_1)this.id_byte[id_private[60]]).id_class() || (vm_3)id_import.id_class[id_private[61]] == null && !C_throws.id_byte().id_return().id_class()) {
         if (!this.id_class(var1, var2)) {
            return id_catch[55];
         } else {
            return ((rrIk_1)this.id_byte[id_private[62]]).id_class() ? this.id_class(var3, var4, var5) : id_catch[56];
         }
      } else {
         return id_catch[54];
      }
   }

   @EventTarget
   public void id_class(q_1 var1) {
      this.id_char();
      if (var1.id_class() == (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_private[16]]) {
         if ((Integer)this.id_byte[id_private[17]] > 0 && ((cb_3)id_import.id_class[id_private[18]]).BL()) {
            Integer var9 = (Integer)this.id_byte[id_private[19]] - (id_catch[28] ? 1 : 0);
            this.id_byte[id_private[20]] = var9;
         }

         if ((Integer)this.id_byte[id_private[21]] > 0) {
            Integer var10 = (Integer)this.id_byte[id_private[22]] - (id_catch[29] ? 1 : 0);
            this.id_byte[id_private[23]] = var10;
         }

         this.id_byte(null);
         if (((Ax_1)id_import.id_class[id_private[24]]).id_finally()) {
            return;
         }

         rjG_2 var3 = (rjG_2)id_import.id_class[id_private[25]];
         if (var3 instanceof rfo_3 var2) {
            an_3 var11 = var2.id_class();
            if (var11 instanceof iB_2 var4 && this.id_class(var11)) {
               this.id_byte(var4);
               this.id_class((iB_2)this.id_byte[id_private[26]]);
               if (this.id_goto()) {
                  this.id_break(var4);
               }
            }
         }
      }

      this.id_break(var1);
   }

   public void id_class(iB_2 var1) {
      this.id_char();
      if (var1 != null && rmD_2.id_break && ((String)((rrIQ)this.id_byte[id_private[104]]).id_byte()).equals(id_finally[21])) {
         if (this.id_throw() && this.id_class(id_protected[8], id_throws[12], id_catch[82], id_catch[83], (id_catch[84] ? 1 : 0))) {
            ((cb_3)id_import.id_class[id_private[105]]).c_(id_catch[85]);
            Integer var6 = Integer.valueOf((id_catch[86] ? 1 : 0));
            this.id_byte[id_private[106]] = var6;
         }
      }
   }

   @EventTarget
   public void id_class(rrAS var1) {
      this.id_char();
      if ((Integer)this.id_byte[id_private[27]] > 0) {
         var1.id_class(id_catch[30]);
      }
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 1807743029;
   }

   @EventTarget
   public void id_class(rrAF var1) {
      this.id_char();
      if ((Integer)this.id_byte[id_private[28]] > 0) {
         var1.id_class(id_catch[31]);
      }
   }

   public boolean id_class(boolean var1, boolean var2, int var3) {
      this.id_char();
      if (((rrQX)rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_private[64]]).id_private().t().id_new()) {
         return id_catch[60];
      }

      if (var1 && !this.id_throw()) {
         return id_catch[61];
      }

      if (var2) {
         double var4 = Math.abs((int)((cb_3)id_import.id_class[id_private[65]]).re() - ((cb_3)id_import.id_class[id_private[66]]).re());
         if (var4 == id_extends[0]) {
            Integer var12 = Integer.valueOf(id_throws[10]);
            this.id_byte[id_private[67]] = var12;
         } else if (var4 == id_extends[1]) {
            Integer var13 = Integer.valueOf(id_throws[11]);
            this.id_byte[id_private[68]] = var13;
         }
      }

      float var5;
      boolean var14;
      if (var3 > 0) {
         rrvy_1 var6 = new rrvy_1((cb_3)id_import.id_class[id_private[69]]);
         var6.id_class(var3);
         var14 = !var6.BL() && (Float)var6.id_throws[id_private[70]] > id_protected[5] ? id_catch[62] : id_catch[63];
         var5 = (Float)var6.id_throws[id_private[71]];
      } else {
         var14 = !((cb_3)id_import.id_class[id_private[72]]).BL() && (Float)((cb_3)id_import.id_class[id_private[73]]).id_throws[id_private[74]] > id_protected[6]
            ? id_catch[64]
            : id_catch[65];
         var5 = (Float)((cb_3)id_import.id_class[id_private[75]]).id_throws[id_private[76]];
      }

      if (((String)((rrIQ)this.id_byte[id_private[77]]).id_byte()).equals(id_finally[20])
         && (Boolean)this.id_byte[id_private[78]]
         && (Float)this.id_byte[id_private[79]] == var5) {
         rrvy_1 var15 = new rrvy_1((cb_3)id_import.id_class[id_private[80]]);
         List var7 = var15.id_else();
         if (var7.size() > (id_catch[66] ? 1 : 0)) {
            return id_catch[67];
         }
      }

      return var14;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 2028490841078140124L;
   }

   public boolean id_class(float var1, int var2) {
      this.id_char();
      if (!rrfo_3.id_class(var1)) {
         return id_catch[57];
      } else {
         return (float)(System.currentTimeMillis() - (Long)this.id_byte[id_private[63]]) >= id_protected[4] - var2 ? id_catch[58] : id_catch[59];
      }
   }

   private static void id_void() {
      id_extends = new double[]{0.43152384527073195, 0.0548933470320776, 0.0, 0.1, 0.0, 0.125, 0.1875};
   }

   public boolean id_break(iB_2 var1) {
      this.id_char();
      boolean var2 = ((String)((rrIQ)this.id_byte[id_private[32]]).id_byte()).equals(id_finally[19]);
      if (this.id_throw() && rmD_2.id_break) {
         if (var2) {
            ((cb_3)id_import.id_class[id_private[33]]).c_(id_catch[34]);
            if ((Integer)this.id_byte[id_private[34]] == 0) {
               Integer var7 = Integer.valueOf((id_catch[35] ? 1 : 0));
               this.id_byte[id_private[35]] = var7;
            }

            return id_catch[36];
         }

         ((cb_3)id_import.id_class[id_private[36]]).c_(id_catch[37]);
         ((Aq_1)((cb_3)id_import.id_class[id_private[37]]).id_break[id_private[38]])
            .id_class(new rmD_2((cb_3)id_import.id_class[id_private[39]], rmU_2.STOP_SPRINTING));
         Boolean var8 = id_catch[38];
         this.id_byte[id_private[40]] = var8;
      }

      ((Ax_1)id_import.id_class[id_private[41]]).id_class((cb_3)id_import.id_class[id_private[42]], var1, id_catch[39]);
      if (var2) {
         int var10002 = (Integer)this.id_byte[id_private[43]] + (id_catch[40] ? 1 : 0);
         Integer var9 = var10002;
         this.id_byte[id_private[44]] = var9;
         if (var10002 >= id_throws[7]) {
            Integer var10 = Integer.valueOf((id_catch[41] ? 1 : 0));
            this.id_byte[id_private[45]] = var10;
            Integer var11 = Integer.valueOf((id_catch[42] ? 1 : 0));
            this.id_byte[id_private[46]] = var11;
         }

         var10002 = (Integer)this.id_byte[id_private[47]] + (id_catch[43] ? 1 : 0);
         Integer var12 = var10002;
         this.id_byte[id_private[48]] = var12;
         if (var10002 >= id_throws[8]) {
            Boolean var13 = id_catch[44];
            this.id_byte[id_private[49]] = var13;
            Float var14 = (Float)((cb_3)id_import.id_class[id_private[50]]).id_throws[id_private[51]];
            this.id_byte[id_private[52]] = var14;
         }

         if ((Integer)this.id_byte[id_private[53]] >= id_throws[9]) {
            Integer var15 = Integer.valueOf((id_catch[45] ? 1 : 0));
            this.id_byte[id_private[54]] = var15;
            Boolean var16 = id_catch[46];
            this.id_byte[id_private[55]] = var16;
            Float var17 = id_protected[2];
            this.id_byte[id_private[56]] = var17;
         }
      }

      Long var18 = System.currentTimeMillis();
      this.id_byte[id_private[57]] = var18;
      return id_catch[47];
   }

   public void id_break(q_1 var1) {
      this.id_char();
      if (var1.id_class() == this.id_this() && (Boolean)this.id_byte[id_private[107]]) {
         ((Aq_1)((cb_3)id_import.id_class[id_private[108]]).id_break[id_private[109]])
            .id_class(new rmD_2((cb_3)id_import.id_class[id_private[110]], rmU_2.START_SPRINTING));
         ((cb_3)id_import.id_class[id_private[111]]).c_(id_catch[87]);
         Boolean var6 = id_catch[88];
         this.id_byte[id_private[112]] = var6;
      }
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_char();
      super.id_throws(var1);
      this.id_byte(null);
      Integer var6 = Integer.valueOf((id_catch[32] ? 1 : 0));
      this.id_byte[id_private[29]] = var6;
      Integer var7 = Integer.valueOf((id_catch[33] ? 1 : 0));
      this.id_byte[id_private[30]] = var7;
      Float var8 = id_protected[1];
      this.id_byte[id_private[31]] = var8;
   }

   public boolean id_goto() {
      return this.id_class(id_protected[3], (id_catch[48] ? 1 : 0), id_catch[49], id_catch[50], (id_catch[51] ? 1 : 0));
   }

   public rrIk_1 id_continue() {
      this.id_char();
      return (rrIk_1)this.id_byte[id_private[128]];
   }

   public boolean id_else() {
      if (this.id_while().id_class()) {
         return id_catch[79];
      } else {
         return ((cb_3)id_import.id_class[id_private[103]]).id_break(rLD.id_private) ? id_catch[80] : id_catch[81];
      }
   }

   private static void id_import() {
      id_private = new short[]{
         0,
         0,
         1,
         2,
         3,
         4,
         5,
         6,
         17,
         0,
         1,
         6,
         2,
         3,
         4,
         5,
         0,
         13,
         57,
         13,
         13,
         12,
         12,
         12,
         55,
         64,
         7,
         13,
         12,
         13,
         12,
         17,
         1,
         57,
         12,
         12,
         57,
         57,
         0,
         57,
         10,
         55,
         57,
         14,
         14,
         14,
         12,
         15,
         15,
         16,
         57,
         31,
         17,
         15,
         15,
         16,
         17,
         11,
         3,
         57,
         4,
         73,
         2,
         11,
         0,
         57,
         57,
         13,
         13,
         57,
         31,
         31,
         57,
         57,
         31,
         57,
         31,
         1,
         16,
         17,
         57,
         57,
         57,
         17,
         57,
         57,
         56,
         57,
         57,
         57,
         57,
         57,
         57,
         18,
         57,
         57,
         57,
         57,
         57,
         57,
         57,
         57,
         57,
         57,
         1,
         57,
         12,
         10,
         57,
         0,
         57,
         57,
         10,
         57,
         57,
         0,
         7,
         6,
         8,
         9,
         8,
         8,
         9,
         7,
         0,
         1,
         2,
         3,
         4,
         5,
         6,
         2,
         12,
         14,
         15,
         16,
         17
      };
   }

   private static void id_instanceof() {
      id_protected = new float[]{-1.0F, -1.0F, -1.0F, 0.5F, 500.0F, 0.0F, 0.0F, 0.8F, 2.0F, -1.0F, 0.0F};
   }

   public iB_2 id_new() {
      this.id_char();
      return (iB_2)this.id_byte[id_private[116]];
   }

   public rrIk_1 id_return() {
      this.id_char();
      return (rrIk_1)this.id_byte[id_private[127]];
   }

   public rrIk_1 id_super() {
      this.id_char();
      return (rrIk_1)this.id_byte[id_private[126]];
   }

   private boolean id_throw() {
      boolean var1 = ((cb_3)id_import.id_class[id_private[81]]).BL();
      if (this.id_else() && !((rqr_3)((cb_3)id_import.id_class[id_private[82]]).id_break[id_private[83]]).id_private && var1) {
         return id_catch[68];
      }

      float var2 = id_protected[7];
      boolean var3 = ((cb_3)id_import.id_class[id_private[84]]).PZ() && !((cb_3)id_import.id_class[id_private[85]]).id_catch(var2)
         ? id_catch[69]
         : id_catch[70];
      boolean var4 = ((gm_3)id_import.id_class[id_private[86]])
         .id_break(((cb_3)id_import.id_class[id_private[87]]).rN().id_protected(id_extends[2], id_extends[3], id_extends[4]));
      double var5 = Math.abs((int)((cb_3)id_import.id_class[id_private[88]]).re() - ((cb_3)id_import.id_class[id_private[89]]).re());
      boolean var7 = (var5 == id_extends[5] || var5 == id_extends[6]) && !var4 ? id_catch[71] : id_catch[72];
      boolean var8 = ((cb_3)id_import.id_class[id_private[90]]).id_throws(iM_2.STANDING) && var1 ? id_catch[73] : id_catch[74];
      boolean var9 = !var4 && var1 ? id_catch[75] : id_catch[76];
      return !((cb_3)id_import.id_class[id_private[91]]).Sy()
            && !((rhx_3)((cb_3)id_import.id_class[id_private[92]]).id_implements[id_private[93]]).id_break
            && !((cb_3)id_import.id_class[id_private[94]]).id_break(rLD.id_goto)
            && !((cb_3)id_import.id_class[id_private[95]]).id_break(rLD.id_package)
            && !((cb_3)id_import.id_class[id_private[96]]).id_break(rLD.id_instanceof)
            && !((cb_3)id_import.id_class[id_private[97]]).id_break(rLD.id_protected)
            && !((cb_3)id_import.id_class[id_private[98]]).Pm()
            && !((cb_3)id_import.id_class[id_private[99]]).o_()
            && !((cb_3)id_import.id_class[id_private[100]]).Y()
            && !((cb_3)id_import.id_class[id_private[101]]).Pe()
            && !((cb_3)id_import.id_class[id_private[102]]).Py()
            && !var3
            && !var7
            && !var8
            && !var9
         ? id_catch[77]
         : id_catch[78];
   }

   public rrIQ id_try() {
      this.id_char();
      return (rrIQ)this.id_byte[id_private[125]];
   }

   public rrIk_1 id_while() {
      this.id_char();
      return (rrIk_1)this.id_byte[id_private[129]];
   }

   private static void id_static() {
      id_throws = new byte[]{2, 5, 2, 3, 3, 2, 4, 2, 14, 15, 2, 3, 50, 18, 9, 10, 11, 12, 13, 14, 15, 16, 17, 3, 2, 14, 2, 15};
   }

   public rrIk_1 id_public() {
      this.id_char();
      return (rrIk_1)this.id_byte[id_private[130]];
   }

   private static void id_abstract() {
      Object[] var0 = new Object[]{2, 14, 15};
      id_break = var0;
   }

   @Override
   public iB_2 id_native() {
      this.id_char();
      if (!((rrIk_1)this.id_byte[id_private[117]]).id_class()) {
         return null;
      }

      iB_2 var1 = this.id_new();
      return var1 == null && (iB_2)this.id_byte[id_private[118]] != null && System.currentTimeMillis() - (Long)this.id_byte[id_private[119]] < id_implements[0]
         ? (iB_2)this.id_byte[id_private[120]]
         : var1;
   }
}
