// Deobfuscated: rrqp_3 -> ItemsOverlay | Items Overlay [Render] (Celestial Beta 1.16.5)
package celestial.modules.render;

import celestial.core.Category;
import celestial.core.Module;
public class ItemsOverlay extends Module {
   private static short[] id_break;
   private static String[] id_byte;

   public ItemsOverlay() {
      super(id_byte[0], id_byte[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_break[0]]);
   }

   private static void ntfClinit() {
      id_new();
      id_continue();
   }

   static {
      ntfClinit();
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 5041061776836629246L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -724660369;
   }

   private static void id_continue() {
      id_break = new short[]{2};
   }

   private static void id_new() {
      id_byte = new String[]{new String("Items Overlay"), new String("Отображает полезные данные о\nпредметах в инвентаре")};
   }
}
