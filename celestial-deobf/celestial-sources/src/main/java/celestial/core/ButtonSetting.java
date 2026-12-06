// Deobfuscated: rrIZ -> ButtonSetting | Button setting [Core] (Celestial Beta 1.16.5)
package celestial.core;

public class ButtonSetting extends Setting {
   private static short[] id_byte;
   public Object[] id_break;
   private static byte[] id_protected;

   public ButtonSetting(Module var1, String var2, Runnable var3) {
      super(var2, var3);
      this.id_native();
      Module var8 = var1;
      this.id_break[id_byte[0]] = var8;
      Runnable var9 = var3;
      this.id_break[id_byte[1]] = var9;
   }

   private static void ntfClinit() {
      id_finally();
      id_extends();
   }

   static {
      ntfClinit();
   }

   public Module id_class() {
      this.id_native();
      return (Module)this.id_break[id_byte[2]];
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -979700072;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -7660900345133855223L;
   }

   public Runnable id_break() {
      this.id_native();
      return (Runnable)this.id_break[id_byte[3]];
   }

   private static void id_finally() {
      id_byte = new short[]{0, 1, 0, 1};
   }

   private static void id_extends() {
      id_protected = new byte[]{2};
   }

   private void id_native() {
      if (this.id_break == null) {
         this.id_break = new Object[id_protected[0]];
         Object[] var1 = this.id_break;
      }
   }
}
