// Deobfuscated: rrpy_3 -> HwHelper | HW Helper [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import java.util.ArrayList;
import java.util.List;
import celestial.core.Category;
import celestial.core.Module;
import celestial.T;
import celestial.rrTF;
import celestial.rrpU_2;
import celestial.rrpf_3;
import celestial.rrpg_3;
import celestial.rrpo_3;
import celestial.rrpp_3;
import celestial.rrpt_3;

public class HwHelper extends Module {
   public Object[] id_break;
   private static byte[] id_byte;
   private static short[] id_protected;
   private static String[] id_throws;

   public HwHelper() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_protected[0]]);
      this.id_else();
      ArrayList var5 = new ArrayList();
      this.id_break[id_protected[1]] = var5;
      rrpt_3 var6 = this.id_class(new rrpt_3(this));
      this.id_break[id_protected[2]] = var6;
      rrpg_3 var7 = this.id_class(new rrpg_3(this));
      this.id_break[id_protected[3]] = var7;
      rrpp_3 var8 = this.id_class(new rrpp_3(this));
      this.id_break[id_protected[4]] = var8;
      rrpf_3 var9 = this.id_class(new rrpf_3(this));
      this.id_break[id_protected[5]] = var9;
      rrpU_2 var10 = this.id_class(new rrpU_2(this));
      this.id_break[id_protected[6]] = var10;
      rrpo_3 var11 = this.id_class(new rrpo_3(this));
      this.id_break[id_protected[7]] = var11;
   }

   private static void ntfClinit() {
      id_super();
      id_this();
      id_continue();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_protected = new short[]{4, 0, 1, 2, 3, 4, 5, 6, 0, 0, 0, 0};
   }

   @Override
   public void id_class(boolean var1) {
      this.id_else();
      super.id_class(var1);

      for (rrTF var3 : (Iterable<rrTF>)(List)this.id_break[id_protected[8]]) {
         var3.aI_();
      }
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 2772057757312276803L;
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 240166308;
   }

   public <T extends rrTF<?>> T id_class(T var1) {
      this.id_else();
      ((List)this.id_break[id_protected[10]]).add(var1);
      return var1;
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_else();
      super.id_throws(var1);

      for (rrTF var3 : (Iterable<rrTF>)(List)this.id_break[id_protected[9]]) {
         var3.aK_();
      }
   }

   private static void id_continue() {
      id_byte = new byte[]{7};
   }

   private void id_else() {
      if (this.id_break == null) {
         this.id_break = new Object[7];
      }
   }

   public List<rrTF<?>> id_new() {
      this.id_else();
      return (List<rrTF<?>>)this.id_break[id_protected[11]];
   }

   private static void id_super() {
      id_throws = new String[]{new String("HW Helper"), new String("Утилитарный модуль для\nHolyWorld")};
   }
}
