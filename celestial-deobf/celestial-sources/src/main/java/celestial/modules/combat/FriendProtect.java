// Deobfuscated: rrnT_2 -> FriendProtect | Friend Protect [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.cG_2;
import celestial.rfo_3;
import celestial.rrAW;
import celestial.rrZW;
public class FriendProtect extends Module {
   private static boolean[] id_break;
   private static String[] id_byte;
   private static short[] id_protected;

   public FriendProtect() {
      super(id_byte[0], id_byte[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_protected[0]]);
   }

   private static void ntfClinit() {
      id_super();
      id_new();
      id_continue();
   }

   static {
      ntfClinit();
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -171361038;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 4037894801017577190L;
   }

   @EventTarget(id_class = -200)
   public void id_class(rrAW var1) {
      rfo_3 var2 = var1.id_class();
      if (var2 != null) {
         if (var2.id_class() instanceof cG_2 var4 && ((rrZW)rrZW.staticFieldsf09fd5e6d24c37ccb4408917cb188133[id_protected[1]]).id_class(var4)) {
            var1.id_class(id_break[0]);
         }
      }
   }

   private static void id_continue() {
      id_protected = new short[2];
   }

   private static void id_new() {
      id_byte = new String[]{new String("Friend Protect"), new String("Отменяет урон по друзьям")};
   }

   private static void id_super() {
      id_break = new boolean[]{true};
   }
}
