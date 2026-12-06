// Deobfuscated: rryb_1 -> TpsSync | Tps Sync [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import celestial.core.Category;
import celestial.core.Module;
public class TpsSync extends Module {
   private static String[] id_break;
   private static short[] id_byte;

   public TpsSync() {
      super(id_break[0], id_break[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_byte[0]]);
   }

   private static void ntfClinit() {
      id_continue();
      id_new();
   }

   static {
      ntfClinit();
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -4107154490091488369L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -975527643;
   }

   private static void id_continue() {
      id_break = new String[]{new String("Tps Sync"), new String("Синхронизирует модули с\nтикрейтом сервера")};
   }

   private static void id_new() {
      id_byte = new short[]{4};
   }
}
