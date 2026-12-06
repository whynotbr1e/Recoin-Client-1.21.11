// Deobfuscated: rrfK_2 -> ColorHelper | Color utils [Core] (Celestial Beta 1.16.5)
package celestial.core;

import java.awt.Color;
import celestial.an_3;
import celestial.cb_3;
import celestial.iB_2;
import celestial.rfU_2;
import celestial.rqR_2;
import celestial.rrfQ_2;
import celestial.rrjZ_2;

public class ColorHelper implements MinecraftAccessor {
   private static byte[] id_class;
   private static float[] id_break;
   private static double[] id_byte;
   private static short[] id_protected;
   private static int[] id_throws;
   private static boolean[] id_case;

   private static void id_byte() {
      id_case = new boolean[]{
         false, false, true, false, false, false, false, false, false, false, false, false, false, false, true, true, false, true, false, false, false
      };
   }

   public static int id_byte(int var0) {
      return var0 >> id_class[11] & id_protected[8];
   }

   private static int id_byte(int var0, int var1) {
      return (int)(rqR_2.id_break() / var0 + var1) % id_protected[15];
   }

   public static int id_byte(int var0, int var1, float var2) {
      var2 = rfU_2.id_class(var2, id_break[20], id_break[21]);
      int var3 = id_byte(var0);
      int var4 = id_protected(var0);
      int var5 = id_break(var0);
      int var6 = id_byte(var1);
      int var7 = id_protected(var1);
      int var8 = id_break(var1);
      float[] var9 = id_class(var3, var4, var5, null);
      float[] var10 = id_class(var6, var7, var8, null);
      int var11 = id_class(
         rrfQ_2.id_break(var9[(id_case[12] ? 1 : 0)], var10[(id_case[13] ? 1 : 0)], var2),
         rrfQ_2.id_break(var9[(id_case[14] ? 1 : 0)], var10[(id_case[15] ? 1 : 0)], var2),
         rrfQ_2.id_break(var9[id_class[16]], var10[id_class[17]], var2)
      );
      return id_class(id_byte(var11), id_protected(var11), id_break(var11), (int)rrfQ_2.id_break(id_throws(var0), id_throws(var1), var2));
   }

   private static void ntfClinit() {
      id_byte();
      id_case();
      id_break();
      id_throws();
      id_protected();
      id_class();
   }

   static {
      ntfClinit();
   }

   public static int id_class(int var0, int var1, int var2, int var3, float var4) {
      return id_class(
         (int)Math.max(var0 * var4, id_break[0]),
         (int)Math.max(var1 * var4, id_break[1]),
         (int)Math.max(var2 * var4, id_break[2]),
         rfU_2.id_class(var3, id_case[3] ? 1 : 0, id_protected[1])
      );
   }

   public static int id_class(int var0, int var1) {
      return rfU_2.id_class(var1, id_case[8] ? 1 : 0, id_protected[7]) << id_class[8] | var0 << id_class[9] | var0 << id_class[10] | var0;
   }

   public static int id_class(int var0, float var1) {
      return id_class(
         (int)Math.max(id_byte(var0) * var1, id_break[3]),
         (int)Math.max(id_protected(var0) * var1, id_break[4]),
         (int)Math.max(id_break(var0) * var1, id_break[5]),
         rfU_2.id_class(id_throws(var0), id_case[4] ? 1 : 0, id_protected[2])
      );
   }

   public static int id_class(float var0, float var1, float var2) {
      int var3 = (id_case[18] ? 1 : 0);
      int var4 = (id_case[19] ? 1 : 0);
      int var5 = (id_case[20] ? 1 : 0);
      if (var1 == id_break[31]) {
         var3 = var4 = var5 = Math.round(var2 * id_break[32]);
      } else {
         float var6 = (var0 - (float)Math.floor(var0)) * id_break[33];
         int var7 = (int)Math.floor(var6);
         float var8 = var6 - var7;
         float var9 = var2 * (id_break[34] - var1);
         float var10 = var2 * (id_break[35] - var1 * var8);
         float var11 = var2 * (id_break[36] - var1 * (id_break[37] - var8));
         switch (var7) {
            case 0:
               var3 = Math.round(var2 * id_break[38]);
               var4 = Math.round(var11 * id_break[39]);
               var5 = Math.round(var9 * id_break[40]);
               break;
            case 1:
               var3 = Math.round(var10 * id_break[41]);
               var4 = Math.round(var2 * id_break[42]);
               var5 = Math.round(var9 * id_break[43]);
               break;
            case 2:
               var3 = Math.round(var9 * id_break[44]);
               var4 = Math.round(var2 * id_break[45]);
               var5 = Math.round(var11 * id_break[46]);
               break;
            case 3:
               var3 = Math.round(var9 * id_break[47]);
               var4 = Math.round(var10 * id_break[48]);
               var5 = Math.round(var2 * id_break[49]);
               break;
            case 4:
               var3 = Math.round(var11 * id_break[50]);
               var4 = Math.round(var9 * id_break[51]);
               var5 = Math.round(var2 * id_break[52]);
               break;
            case 5:
               var3 = Math.round(var2 * id_break[53]);
               var4 = Math.round(var9 * id_break[54]);
               var5 = Math.round(var10 * id_break[55]);
         }
      }

      return id_throws[1] | var3 << id_class[20] | var4 << id_class[21] | var5;
   }

   public static int id_class(float var0) {
      return id_case((int)var0);
   }

   public static int id_class(int var0, int var1, int var2, int var3, boolean var4) {
      int var5 = id_byte(var0, var1);
      var5 = (var5 >= id_protected[16] ? id_protected[17] - var5 : var5) * id_class[15];
      float var6 = var5 / id_break[19];
      return var4 ? id_byte(var2, var3, var6) : id_break(var2, var3, var6);
   }

   public static int id_class(an_3 var0) {
      return id_break(Color.RED.getRGB(), Color.GREEN.getRGB(), ((cb_3)id_import.id_class[id_protected[18]]).id_implements(var0) / id_break[58]);
   }

   public static int id_class(int var0, int var1, float var2) {
      float[] var3 = new float[id_class[0]];
      float[] var4 = new float[id_class[1]];
      float[] var5 = new float[id_class[2]];
      id_class(id_byte(var0), id_protected(var0), id_break(var0), var3);
      id_class(id_byte(var1), id_protected(var1), id_break(var1), var4);

      for (int var6 = (id_case[0] ? 1 : 0); var6 < id_class[3]; var6++) {
         var5[var6] = var3[var6] + var2 * (var4[var6] - var3[var6]);
      }

      return id_class(var5[(id_case[1] ? 1 : 0)], var5[(id_case[2] ? 1 : 0)], var5[id_class[4]]);
   }

   public static int id_class(int var0, int var1, int var2, int var3) {
      return rfU_2.id_class(var3, id_case[7] ? 1 : 0, id_protected[5]) << id_class[5] | var0 << id_class[6] | var1 << id_class[7] | var2;
   }

   public static int id_class(int var0, int var1, int var2) {
      return id_class(var0, var1, var2, id_protected[6]);
   }

   public static float[] id_class(int var0) {
      return Color.RGBtoHSB(id_byte(var0), id_protected(var0), id_break(var0), null);
   }

   public static int id_class(int var0, int var1, float var2, float var3, float var4) {
      float var5 = id_byte(var0, var1);
      var5 = (float)(var5 % id_byte[0]);
      float var7;
      return id_break(
         Color.HSBtoRGB((var7 = var5 % id_break[14]) / id_break[15] < id_byte[1] ? -(var7 / id_break[16]) : var7 / id_break[17], var2, var3),
         Math.max(id_case[11] ? 1 : 0, Math.min(id_protected[14], (int)(var4 * id_break[18])))
      );
   }

   private static void id_class() {
      id_throws = new int[]{16777215, -16777216};
   }

   public static int id_class(float var0, int var1) {
      return id_break(id_case((int)var0), var1);
   }

   public static int id_class(iB_2 var0) {
      return id_break(Color.RED.getRGB(), Color.GREEN.getRGB(), id_break[59] - rrjZ_2.id_class(var0));
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 4937035723616035461L;
   }

   public static float[] id_class(int var0, int var1, int var2, float[] var3) {
      if (var3 == null) {
         var3 = new float[id_class[18]];
      }

      int var4 = Math.max(var0, Math.max(var1, var2));
      int var5 = Math.min(var0, Math.min(var1, var2));
      float var6 = var4 / id_break[22];
      float var7 = var4 != 0 ? (float)(var4 - var5) / var4 : id_break[23];
      float var8 = id_break[24];
      if (var7 != id_break[25]) {
         float var9 = (float)(var4 - var0) / (var4 - var5);
         float var10 = (float)(var4 - var1) / (var4 - var5);
         float var11 = (float)(var4 - var2) / (var4 - var5);
         if (var0 == var4) {
            var8 = var11 - var10;
         } else if (var1 == var4) {
            var8 = id_break[26] + var9 - var11;
         } else {
            var8 = id_break[27] + var10 - var9;
         }

         var8 /= id_break[28];
         if (var8 < id_break[29]) {
            var8 += id_break[30];
         }
      }

      var3[(id_case[16] ? 1 : 0)] = var8;
      var3[(id_case[17] ? 1 : 0)] = var7;
      var3[id_class[19]] = var6;
      return var3;
   }

   public static int id_break(int var0, float var1) {
      return id_class(
         (int)Math.min(id_byte(var0) / var1, id_break[9]),
         (int)Math.min(id_protected(var0) / var1, id_break[10]),
         (int)Math.min(id_break(var0) / var1, id_break[11]),
         rfU_2.id_class(id_throws(var0), id_case[6] ? 1 : 0, id_protected[4])
      );
   }

   private static void id_break() {
      id_break = new float[]{
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         360.0F,
         255.0F,
         360.0F,
         360.0F,
         360.0F,
         360.0F,
         255.0F,
         360.0F,
         0.0F,
         1.0F,
         255.0F,
         0.0F,
         0.0F,
         0.0F,
         2.0F,
         4.0F,
         6.0F,
         0.0F,
         1.0F,
         0.0F,
         255.0F,
         6.0F,
         1.0F,
         1.0F,
         1.0F,
         1.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         255.0F,
         0.0F,
         1.0F,
         30.0F,
         1.0F
      };
   }

   public static int id_break(int var0, int var1, float var2) {
      var2 = rfU_2.id_class(var2, id_break[56], id_break[57]);
      return id_class(
         Math.round(rrfQ_2.id_break(id_byte(var0), id_byte(var1), var2)),
         Math.round(rrfQ_2.id_break(id_protected(var0), id_protected(var1), var2)),
         Math.round(rrfQ_2.id_break(id_break(var0), id_break(var1), var2)),
         Math.round(rrfQ_2.id_break(id_throws(var0), id_throws(var1), var2))
      );
   }

   public static int id_break(int var0, int var1) {
      return rfU_2.id_class(var1, id_case[9] ? 1 : 0, id_protected[12]) << id_class[14] | var0 & id_throws[0];
   }

   public static int id_break(int var0, int var1, float var2, float var3, float var4) {
      float var5 = id_byte(var0, var1) / id_break[12];
      return id_break(id_class(var5, var2, var3), Math.max(id_case[10] ? 1 : 0, Math.min(id_protected[13], (int)(var4 * id_break[13]))));
   }

   public static int id_break(int var0, int var1, int var2, int var3, float var4) {
      return id_class(
         (int)Math.min(var0 / var4, id_break[6]),
         (int)Math.min(var1 / var4, id_break[7]),
         (int)Math.min(var2 / var4, id_break[8]),
         rfU_2.id_class(var3, id_case[5] ? 1 : 0, id_protected[3])
      );
   }

   public static int id_break(int var0) {
      return var0 & id_protected[10];
   }

   private static void id_throws() {
      id_byte = new double[]{360.0, 0.5};
   }

   public static int id_throws(int var0) {
      return var0 >> id_class[13] & id_protected[11];
   }

   private static int id_catch(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 400201265;
   }

   private static void id_case() {
      id_protected = new short[]{7, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 360, 180, 360, 57};
   }

   private static int id_case(int var0) {
      return ((ThemeType)ClickGuiTheme.id_class[id_protected[0]]).id_class().apply(var0);
   }

   public static int id_protected(int var0) {
      return var0 >> id_class[12] & id_protected[9];
   }

   private static void id_protected() {
      id_class = new byte[]{3, 3, 3, 3, 2, 24, 16, 8, 24, 16, 8, 16, 8, 24, 24, 2, 2, 2, 3, 2, 16, 8};
   }
}
