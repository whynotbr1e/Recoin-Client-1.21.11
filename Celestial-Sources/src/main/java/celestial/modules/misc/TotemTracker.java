// Deobfuscated: rryG -> TotemTracker | Totem Tracker [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.an_3;
import celestial.cb_3;
import celestial.rVi_1;
import celestial.rdn_3;
import celestial.rgF_2;
import celestial.rgN_2;
import celestial.rhd_3;
import celestial.rrAp_1;
import celestial.rrfu_3;
import celestial.rrjZ_2;
public class TotemTracker extends Module {
   private static String[] id_break;
   private static short[] id_byte;

   public TotemTracker() {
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
      return Long.rotateLeft(var0, 32) ^ 996364963030403922L;
   }

   @EventTarget
   public void id_class(rrAp_1 var1) {
      rhd_3 var2 = var1.id_break();
      rdn_3 var3 = var1.id_class();
      rVi_1 var4 = new rgN_2(id_break[2]).id_class(rgF_2.GRAY);
      if (var2 == (cb_3)id_import.id_class[id_byte[1]]) {
         var4.id_break(id_break[3]);
      } else {
         var4.id_class(rrjZ_2.id_byte((an_3)var2)).id_break(id_break[4]);
      }

      var4.id_class(var3.id_continue()).id_break(id_break[5]).id_break(var3.id_public() ? rgF_2.GREEN + "✔" : rgF_2.RED + "✖");
      rrfu_3.id_class(var4);
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -763390420;
   }

   private static void id_continue() {
      id_break = new String[]{
         new String("Totem Tracker"),
         new String("Отслеживает снос тотемов"),
         new String(""),
         new String("Вы потеряли "),
         new String(" потерял "),
         new String(", зачарован: ")
      };
   }

   private static void id_new() {
      id_byte = new short[]{4, 57};
   }
}
