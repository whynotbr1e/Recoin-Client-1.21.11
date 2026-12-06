// Deobfuscated: rrfn_3 -> FuntimeEnchantment | Funtime enchant DTO [Core] (Celestial Beta 1.16.5)
package celestial.core;

public class FuntimeEnchantment {
   public Object[] id_class;
   private static byte[] id_break;
   private static short[] id_byte;
   private static boolean[] id_protected;

   private static void id_byte() {
      id_protected = new boolean[]{true, true, false};
   }

   public FuntimeEnchantment(String var1, int var2) {
      this.id_throws();
      String var7 = var1;
      this.id_class[id_byte[0]] = var7;
      Integer var8 = var2;
      this.id_class[id_byte[1]] = var8;
   }

   private static void ntfClinit() {
      id_byte();
      id_protected();
      id_case();
   }

   static {
      ntfClinit();
   }

   @Override
   public String toString() {
      return "FuntimeCustomEnchantmentWrapper{enchantment='" + (String)this.id_class[id_byte[2]] + "', level=" + (Integer)this.id_class[id_byte[3]] + "}";
   }

   public static FuntimeEnchantment id_class(String var0) {
      return id_class(var0, (id_protected[0] ? 1 : 0));
   }

   public String id_class() {
      return (String)this.id_class[id_byte[4]];
   }

   public static FuntimeEnchantment id_class(String var0, int var1) {
      return new FuntimeEnchantment(var0, var1);
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -447814090;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 8520792010658519645L;
   }

   public int id_break() {
      return (Integer)this.id_class[id_byte[5]];
   }

   private void id_throws() {
      if (this.id_class == null) {
         this.id_class = new Object[2];
         this.id_class[1] = 0;
      }
   }

   private static void id_case() {
      id_break = new byte[]{2};
   }

   private static void id_protected() {
      id_byte = new short[]{0, 1, 0, 1, 0, 1};
   }
}
