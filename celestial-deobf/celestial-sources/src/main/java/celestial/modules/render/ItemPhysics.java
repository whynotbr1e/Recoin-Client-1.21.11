// Deobfuscated: rrqy_3 -> ItemPhysics | Item Physics [Render] (Celestial Beta 1.16.5)
package celestial.modules.render;

import celestial.core.Category;
import celestial.core.Module;
import celestial.rrIm_1;
public class ItemPhysics extends Module {
   private static float[] id_byte;
   private static String[] id_protected;
   public Object[] id_break;
   private static boolean[] id_throws;
   private static short[] id_catch;

   public ItemPhysics() {
      super(id_protected[0], id_protected[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_catch[0]]);
      this.id_this();
      rrIm_1 var5 = new rrIm_1(id_protected[2], id_byte[0], id_byte[1], id_byte[2], id_byte[3]);
      this.id_break[id_catch[1]] = var5;
      this.id_class((rrIm_1)this.id_break[id_catch[2]]);
   }

   private static void ntfClinit() {
      id_return();
      id_else();
      id_super();
      id_continue();
   }

   static {
      ntfClinit();
   }

   private void id_this() {
      if (this.id_break == null) {
         this.id_break = new Object[1];
      }
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 4334536060028415510L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 1457275704;
   }

   private static void id_continue() {
      id_byte = new float[]{5.0F, 2.0F, 7.0F, 0.1F};
   }

   private static void id_else() {
      id_protected = new String[]{new String("Item Physics"), new String("Реалистичная физика предметов"), new String("Скорость вращения")};
   }

   public float id_new() {
      this.id_this();
      return (Float)((rrIm_1)this.id_break[id_catch[3]]).id_byte();
   }

   private static void id_return() {
      id_throws = new boolean[]{true};
   }

   private static void id_super() {
      id_catch = new short[]{2, 0, 0, 0};
   }
}
