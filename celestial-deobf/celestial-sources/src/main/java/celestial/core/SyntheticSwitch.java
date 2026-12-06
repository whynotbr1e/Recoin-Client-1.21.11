// Deobfuscated: rrZR -> SyntheticSwitch | Vineflower synthetic switch-map [Core] (Celestial Beta 1.16.5)
package celestial.core;

// $VF: synthetic class
public class SyntheticSwitch {
   public static Object[] id_class;
   private static boolean[] id_break;
   private static byte[] id_byte;

   private static void id_byte() {
      id_break = new boolean[]{false, false, true, true, false, false, false, true};
   }

   private static void ntfClinit() {
      id_byte();
      id_class();
      id_break();
   }

   static {
      ntfClinit();
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -4973301509855501414L;
   }

   private static void id_class() {
      id_byte = new byte[]{2, 2, 3};
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 748739808;
   }

   private static void id_break() {
      Object[] var0 = new Object[]{new int[]{3, 1, 2}};
      id_class = var0;
   }
}
