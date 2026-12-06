// Deobfuscated: rrvr_2 -> ThemeManager | Theme manager [Core] (Celestial Beta 1.16.5)
package celestial.core;

import java.util.Arrays;
import celestial.rrvP;

public class ThemeManager {
   public int ordinal() { return 0; }
   public String name() { return toString(); }
   private static void ntfClinit() {
      id_protected();
      id_private();
      id_byte();
      id_throws();
      id_case();
   }

   private static short[] shortsc3c8b26240a53959b0b3ce0fbbe0f311;
   public Object[] fieldsc3c8b26240a53959b0b3ce0fbbe0f311;
   public static Object[] staticFieldsc3c8b26240a53959b0b3ce0fbbe0f311;
   private static String[] stringsc3c8b26240a53959b0b3ce0fbbe0f311;
   private static boolean[] booleansc3c8b26240a53959b0b3ce0fbbe0f311;
   private static byte[] bytesc3c8b26240a53959b0b3ce0fbbe0f311;

   private static void id_byte() {
      shortsc3c8b26240a53959b0b3ce0fbbe0f311 = new short[]{1, 0, 17, 1, 0, 1, 1, 1, 0, 1, 0};
   }

   ThemeManager() {
      this.id_implements();
      rrvP[] var7 = rrvP.values();
      this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311[shortsc3c8b26240a53959b0b3ce0fbbe0f311[1]] = var7;
      rrvP var8 = (rrvP)rrvP.staticFieldsf01ecca4eb60322eb4dd34fd4e806aa5[shortsc3c8b26240a53959b0b3ce0fbbe0f311[2]];
      this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311[shortsc3c8b26240a53959b0b3ce0fbbe0f311[3]] = var8;
   }

   static {
      ntfClinit();
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 3808594880402332946L;
   }

   public rrvP[] id_class() {
      return (rrvP[])this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311[shortsc3c8b26240a53959b0b3ce0fbbe0f311[8]];
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -213329021;
   }

   public void id_class(rrvP var1) {
      rrvP var6 = var1;
      this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311[shortsc3c8b26240a53959b0b3ce0fbbe0f311[7]] = var6;
   }

   public rrvP id_break() {
      return (rrvP)this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311[shortsc3c8b26240a53959b0b3ce0fbbe0f311[9]];
   }

   public void id_break(String var1) {
      rrvP var6 = Arrays.<rrvP>stream((rrvP[])this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311[shortsc3c8b26240a53959b0b3ce0fbbe0f311[4]])
         .filter(var1x -> var1x.id_byte().equals(var1))
         .findFirst()
         .orElse((rrvP)this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311[shortsc3c8b26240a53959b0b3ce0fbbe0f311[5]]);
      this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311[shortsc3c8b26240a53959b0b3ce0fbbe0f311[6]] = var6;
   }

   private static void id_throws() {
      bytesc3c8b26240a53959b0b3ce0fbbe0f311 = new byte[]{2, 2};
   }

   private static void id_case() {
      Object[] var0 = new Object[]{new ThemeManager(), null};
      var0[1] = new ThemeManager[]{(ThemeManager)var0[0]};
      staticFieldsc3c8b26240a53959b0b3ce0fbbe0f311 = var0;
   }

   private void id_implements() {
      if (this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311 == null) {
         this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311 = new Object[bytesc3c8b26240a53959b0b3ce0fbbe0f311[0]];
         Object[] var1 = this.fieldsc3c8b26240a53959b0b3ce0fbbe0f311;
      }
   }

   private static void id_protected() {
      booleansc3c8b26240a53959b0b3ce0fbbe0f311 = new boolean[]{true, false, false, false, true};
   }

   private static void id_private() {
      stringsc3c8b26240a53959b0b3ce0fbbe0f311 = new String[]{new String("INSTANCE")};
   }
}
