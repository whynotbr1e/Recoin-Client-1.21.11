// Deobfuscated: rrZu_1 -> ClickGuiScreen | ClickGUI screen [Core] (Celestial Beta 1.16.5)
package celestial.core;

import celestial.Ml_1;
import celestial.Zg_1;
import celestial.rdn_3;
import celestial.rgP_2;
import celestial.rqO_2;
import celestial.rrFK;
import celestial.rrIJ;
import celestial.rrNG;
import celestial.rrNM;
import celestial.rrQK;
import celestial.rrQX;
import celestial.rrQo_1;
import celestial.rrZF;
import celestial.rrZv_1;
import celestial.rrfD_2;
import celestial.rrtu_3;
import celestial.rrvE;
import celestial.rrvJ;
import celestial.rrvS;
import celestial.rrvd_1;
import celestial.rrvk_1;
import celestial.vm_3;
public class ClickGuiScreen extends vm_3 implements Zg_1, rrZF, rrZv_1, rrvE {
   private static short[] id_else;
   private static String[] id_synchronized;
   private static boolean[] id_return;
   private static byte[] id_public;
   public static Object[] id_class;
   private static float[] id_goto;
   public Object[] id_throws;

   public void id_char() {
      this.id_default();
      Integer var5 = id_const.id_extends() / id_public[2] - id_else[77];
      this.id_throws[id_else[78]] = var5;
      Integer var6 = id_const.id_native() / id_public[3] - id_else[79];
      this.id_throws[id_else[80]] = var6;
   }

   public void id_byte(boolean var1) {
      this.id_default();
      Boolean var6 = var1;
      this.id_throws[id_else[87]] = var6;
   }

   @Override
   public rdn_3 id_byte() {
      this.id_default();
      return ((rrvJ)this.id_throws[id_else[83]]).ag_();
   }

   public void id_int() {
      this.id_continue();
      id_import.id_break(this);
   }

   public boolean id_long() {
      this.id_default();
      return (Boolean)this.id_throws[id_else[86]];
   }

   public void id_float() {
      rrIJ var1 = ((rrQX)rrQX.staticFields09f1f28026cd378cb9df490a64ac8f2a[id_else[81]]).id_catch();
      var1.id_catch();
   }

   public ClickGuiScreen() {
      super(rgP_2.id_byte(id_synchronized[0]));
      this.id_default();
      rrNM var5 = new rrNM((rrQK)rrQK.staticFieldsd7edc8a98bf936d38fa97cfea6cbd552[id_else[0]], id_goto[0]);
      this.id_throws[id_else[1]] = var5;
      ClickGuiScreen var6 = this;
      id_class[id_else[2]] = var6;
      rrvJ var7 = new rrvJ(this, (rrtu_3)id_class[id_else[3]]);
      this.id_throws[id_else[4]] = var7;
      rrvS var8 = new rrvS(this);
      this.id_throws[id_else[5]] = var8;
   }

   private static void ntfClinit() {
      id_short();
      id_static();
      id_strictfp();
      id_void();
      id_import();
      id_const();
   }

   static {
      ntfClinit();
   }

   public rrvJ id_interface() {
      this.id_default();
      return (rrvJ)this.id_throws[id_else[84]];
   }

   public void id_class(rrFK var1) {
      this.id_default();
      ((rrvJ)this.id_throws[id_else[69]]).id_class(var1);
   }

   @Override
   public boolean id_class(double var1, double var3, int var5) {
      this.id_default();
      ((rrvJ)this.id_throws[id_else[54]]).id_break((Integer)rrvk_1.id_class[id_else[55]], (Integer)rrvk_1.id_class[id_else[56]], var5);
      ((rrvS)this.id_throws[id_else[57]]).id_class(var5);
      ((rrtu_3)id_class[id_else[58]]).id_class((int)var1, (int)var3, var5);
      return super.id_class(var1, var3, var5);
   }

   @Override
   public boolean id_class(double var1, double var3, double var5) {
      this.id_default();
      ((rrvJ)this.id_throws[id_else[40]])
         .id_class(
            (rrtu_3)id_class[id_else[41]],
            (Integer)rrvk_1.id_class[id_else[42]],
            (Integer)rrvk_1.id_class[id_else[43]],
            var5,
            (Boolean)this.id_throws[id_else[44]]
         );
      ((rrtu_3)id_class[id_else[45]])
         .id_class(
            (rrtu_3)id_class[id_else[46]],
            (Integer)rrvk_1.id_class[id_else[47]],
            (Integer)rrvk_1.id_class[id_else[48]],
            var5,
            id_return[7],
            (Boolean)this.id_throws[id_else[49]]
         );
      return super.id_class(var1, var3, var5);
   }

   public boolean id_class(int var1, int var2) {
      this.id_default();
      return var1 >= (Integer)this.id_throws[id_else[71]]
            && var1 <= (Integer)this.id_throws[id_else[72]] + id_public[0]
            && var2 >= (Integer)this.id_throws[id_else[73]]
            && var2 <= (Integer)this.id_throws[id_else[74]] + id_public[1]
         ? id_return[12]
         : id_return[13];
   }

   @Override
   public boolean id_class(int var1, int var2, int var3) {
      this.id_default();
      ((rrvJ)this.id_throws[id_else[50]]).id_class(var1, var2, var3);
      ((rrtu_3)id_class[id_else[51]]).id_byte(var1, var2, var3);
      boolean var4 = super.id_class(var1, var2, var3);
      ((rrvJ)this.id_throws[id_else[52]]).id_byte(var1, var2, var3);
      ((rrtu_3)id_class[id_else[53]]).id_break(var1, var2, var3);
      return var4;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 4178018201638223632L;
   }

   @Override
   public void id_class(Ml_1 var1, int var2, int var3, float var4) {
      this.id_default();
      if (ClickGuiTheme.id_throws() || !(Boolean)this.id_throws[id_else[8]]) {
         if (!(Boolean)this.id_throws[id_else[9]]) {
            ((rrNM)this.id_throws[id_else[10]]).id_class(!this.id_public() ? id_return[0] : id_return[1]);
         }

         rrvk_1.id_class(
            var1,
            () -> rrfD_2.id_protected(var1, id_goto[6], id_goto[7], id_const.id_new(), id_const.id_continue(), id_public[4]),
            Math.max((id_return[2] ? 1 : 0), (int)(id_goto[1] * ((rrNM)this.id_throws[id_else[11]]).id_byte()))
         );
         var1.id_class();
         rrQo_1.id_class(
            var1,
            ((Integer)this.id_throws[id_else[12]]).intValue(),
            ((Integer)this.id_throws[id_else[13]]).intValue(),
            id_goto[2],
            id_goto[3],
            ((rrNM)this.id_throws[id_else[14]]).id_byte()
         );
         ((rrvS)this.id_throws[id_else[15]]).id_class((Integer)rrvk_1.id_class[id_else[16]], (Integer)rrvk_1.id_class[id_else[17]]);
         ((rrvJ)this.id_throws[id_else[18]])
            .id_class(
               var1,
               (rrtu_3)id_class[id_else[19]],
               ((Integer)this.id_throws[id_else[20]]).intValue(),
               ((Integer)this.id_throws[id_else[21]]).intValue(),
               id_goto[4],
               id_goto[5],
               (Integer)rrvk_1.id_class[id_else[22]],
               (Integer)rrvk_1.id_class[id_else[23]],
               id_return[3]
            );
         ((rrtu_3)id_class[id_else[24]])
            .id_class(var1, (Integer)rrvk_1.id_class[id_else[25]], (Integer)rrvk_1.id_class[id_else[26]], (Boolean)this.id_throws[id_else[27]]);
         var1.id_break();
         super.id_class(var1, var2, var3, var4);
      }
   }

   public void id_class(float var1, float var2) {
      this.id_default();
      Integer var7 = (int)var1;
      this.id_throws[id_else[75]] = var7;
      Integer var8 = (int)var2;
      this.id_throws[id_else[76]] = var8;
   }

   @Override
   public boolean id_class(char var1, int var2) {
      this.id_default();
      ((rrvJ)this.id_throws[id_else[59]]).id_class(var1, var2);
      ((rrtu_3)id_class[id_else[60]]).id_class(var1, var2);
      return super.id_class(var1, var2);
   }

   private void id_default() {
      if (this.id_throws == null) {
         this.id_throws = new Object[id_public[6]];
         Object[] var1 = this.id_throws;
         var1[id_public[7]] = id_return[17];
         var1[id_public[8]] = Integer.valueOf((id_return[18] ? 1 : 0));
         var1[id_public[9]] = Integer.valueOf((id_return[19] ? 1 : 0));
      }
   }

   private static void id_short() {
      id_return = new boolean[]{
         true, false, true, true, true, true, false, true, false, false, false, false, true, false, true, false, true, false, false, false
      };
   }

   private static void id_void() {
      id_goto = new float[]{0.3F, 10.0F, 363.0F, 300.0F, 363.0F, 300.0F, 0.0F, 0.0F};
   }

   @Override
   public boolean id_break(double var1, double var3, int var5) {
      this.id_default();
      ((rrvJ)this.id_throws[id_else[28]])
         .id_class((rrtu_3)id_class[id_else[29]], (Integer)rrvk_1.id_class[id_else[30]], (Integer)rrvk_1.id_class[id_else[31]], var5, id_return[4]);
      ((rrvS)this.id_throws[id_else[32]])
         .id_class((rrtu_3)id_class[id_else[33]], (Integer)rrvk_1.id_class[id_else[34]], (Integer)rrvk_1.id_class[id_else[35]], var5, id_return[5]);
      ((rrtu_3)id_class[id_else[36]])
         .id_class((Integer)rrvk_1.id_class[id_else[37]], (Integer)rrvk_1.id_class[id_else[38]], var5, id_return[6], (Boolean)this.id_throws[id_else[39]]);
      return super.id_break((double)var1, (double)var3, var5);
   }

   private static int id_break(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1680184854;
   }

   public int id_finally() {
      this.id_default();
      return (Integer)this.id_throws[id_else[89]];
   }

   private static void id_const() {
      Object[] var0 = new Object[]{null, new rrtu_3(), new rqO_2(id_synchronized[1])};
      id_class = var0;
   }

   private static void id_import() {
      id_public = new byte[]{100, 30, 4, 4, -1, 2, 6, 3, 4, 5, 3};
   }

   @Override
   public rrNG id_package() {
      this.id_default();
      return (rrNM)this.id_throws[id_else[82]];
   }

   @Override
   public void id_try() {
      this.id_default();
      super.id_try();
      ((rrtu_3)id_class[id_else[65]]).id_catch();
      ((rrvS)this.id_throws[id_else[66]]).id_class(id_return[9]);
   }

   private static void id_static() {
      id_synchronized = new String[]{new String("ClickGUI"), new String("shaders/post/desaturate.json")};
   }

   @Override
   public void id_private() {
      this.id_default();
      super.id_private();
      ((rrvJ)this.id_throws[id_else[67]]).id_protected();
      ((rrtu_3)id_class[id_else[68]]).id_private();
   }

   public int id_abstract() {
      this.id_default();
      return (Integer)this.id_throws[id_else[88]];
   }

   @Override
   public boolean id_final() {
      return this.id_public() && !this.id_package().id_case() ? id_return[14] : id_return[15];
   }

   public rrvS id_native() {
      this.id_default();
      return (rrvS)this.id_throws[id_else[85]];
   }

   private static void id_strictfp() {
      id_else = new short[]{
         2,
         2,
         0,
         1,
         0,
         1,
         1,
         0,
         3,
         3,
         2,
         2,
         4,
         5,
         2,
         1,
         0,
         1,
         0,
         1,
         4,
         5,
         0,
         1,
         1,
         0,
         1,
         3,
         0,
         1,
         0,
         1,
         1,
         1,
         0,
         1,
         1,
         0,
         1,
         3,
         0,
         1,
         0,
         1,
         3,
         1,
         1,
         0,
         1,
         3,
         0,
         1,
         0,
         1,
         0,
         0,
         1,
         1,
         1,
         0,
         1,
         0,
         1,
         2,
         1,
         1,
         1,
         0,
         1,
         0,
         0,
         4,
         4,
         5,
         5,
         4,
         5,
         181,
         4,
         150,
         5,
         0,
         2,
         0,
         0,
         1,
         3,
         3,
         4,
         5
      };
   }

   @Override
   public boolean E_() {
      return ((rrvd_1)rrvd_1.staticFieldsf24d96aa22ff35f08b8eb2172b2f28e7[id_else[70]]).id_break() ? id_return[10] : super.E_();
   }

   @Override
   public void v_() {
      this.id_default();
      super.v_();
      this.id_char();
      ((rrtu_3)id_class[id_else[6]]).id_break();
      ((rrvJ)this.id_throws[id_else[7]]).id_catch();
      this.id_float();
   }

   @Override
   public boolean z_() {
      return id_return[11];
   }

   @Override
   public void w_() {
      this.id_default();
      super.w_();
      ((rrvJ)this.id_throws[id_else[61]]).id_private();
      ((rrtu_3)id_class[id_else[62]]).id_catch();
      ((rrNM)this.id_throws[id_else[63]]).id_break();
      ((rrvS)this.id_throws[id_else[64]]).id_class(id_return[8]);
   }
}
