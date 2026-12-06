// Deobfuscated: rrCF -> FastSwap | Fast Swap [Combat] (Celestial Beta 1.16.5)
package celestial.modules.combat;

import java.util.ArrayList;
import java.util.List;
import celestial.core.Category;
import celestial.core.Module;
import celestial.T;
import celestial.rrCL;
import celestial.rrCQ;
import celestial.rrCc_1;
import celestial.rrCl_1;
import celestial.rrCm_1;
import celestial.rrCn_1;
import celestial.rrTF;

public class FastSwap extends Module {
   public Object[] id_break;
   private static byte[] id_byte;
   private static short[] id_protected;
   private static String[] id_throws;

   public FastSwap() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_protected[0]]);
      this.id_super();
      ArrayList var5 = new ArrayList();
      this.id_break[id_protected[1]] = var5;
      rrCQ var6 = this.id_class(new rrCQ(this));
      this.id_break[id_protected[2]] = var6;
      rrCl_1 var7 = this.id_class(new rrCl_1(this));
      this.id_break[id_protected[3]] = var7;
      rrCc_1 var8 = this.id_class(new rrCc_1(this));
      this.id_break[id_protected[4]] = var8;
      rrCm_1 var9 = this.id_class(new rrCm_1(this));
      this.id_break[id_protected[5]] = var9;
      rrCL var10 = this.id_class(new rrCL(this));
      this.id_break[id_protected[6]] = var10;
      rrCn_1 var11 = this.id_class(new rrCn_1(this));
      this.id_break[id_protected[7]] = var11;
   }

   private static void ntfClinit() {
      id_this();
      id_new();
      id_continue();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_throws = new String[]{new String("Fast Swap"), new String("Меняет предмет в основной руке")};
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1441733385;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -5758067580203938874L;
   }

   @Override
   public void id_class(boolean var1) {
      this.id_super();
      super.id_class(var1);

      for (rrTF var3 : (Iterable<rrTF>)(List)this.id_break[id_protected[8]]) {
         var3.aI_();
      }
   }

   public <T extends rrTF<?>> T id_class(T var1) {
      this.id_super();
      ((List)this.id_break[id_protected[10]]).add(var1);
      return var1;
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_super();
      super.id_throws(var1);

      for (rrTF var3 : (Iterable<rrTF>)(List)this.id_break[id_protected[9]]) {
         var3.aK_();
      }
   }

   private static void id_continue() {
      id_byte = new byte[]{7};
   }

   private static void id_new() {
      id_protected = new short[]{0, 0, 1, 2, 3, 4, 5, 6, 0, 0, 0};
   }

   private void id_super() {
      if (this.id_break == null) {
         this.id_break = new Object[7];
      }
   }
}
