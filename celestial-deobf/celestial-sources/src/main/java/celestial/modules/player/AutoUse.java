// Deobfuscated: rrlI_2 -> AutoUse | Auto Use [Player] (Celestial Beta 1.16.5)
package celestial.modules.player;

import java.util.ArrayList;
import java.util.List;
import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.T;
import celestial.V;
import celestial.j_1;
import celestial.rrlV_2;
import celestial.rrlf_3;
import celestial.rrlg_3;

public class AutoUse extends Module {
   private static boolean[] id_byte;
   public Object[] id_break;
   private static short[] id_protected;
   private static String[] id_throws;

   public AutoUse() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_protected[0]]);
      this.id_super();
      ArrayList var5 = new ArrayList();
      this.id_break[id_protected[1]] = var5;
      this.id_break(new rrlV_2(this));
      this.id_break(new rrlf_3(this));
   }

   private static void ntfClinit() {
      id_this();
      id_continue();
      id_new();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_byte = new boolean[]{true, false, true};
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -834626668;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 6804091756383992238L;
   }

   @Override
   public void id_class(boolean var1) {
      this.id_super();

      for (rrlg_3 var3 : (Iterable<rrlg_3>)(List)this.id_break[id_protected[4]]) {
         var3.aI_();
      }

      super.id_class(var1);
   }

   public boolean id_class(rrlg_3 var1) {
      this.id_super();

      for (rrlg_3 var3 : (Iterable<rrlg_3>)(List)this.id_break[id_protected[6]]) {
         if (var1 != var3 && !var3.id_throws()) {
            return id_byte[0];
         }
      }

      return id_byte[1];
   }

   @EventTarget
   public void id_class(j_1 var1) {
      this.id_super();
      if (var1.id_class() == (V)V.staticFields30e1cd8580ce39faa61be3646b7cc079[id_protected[2]]) {
         for (rrlg_3 var3 : (Iterable<rrlg_3>)(List)this.id_break[id_protected[3]]) {
            var3.id_protected();
         }
      }
   }

   public <T extends rrlg_3> void id_break(T var1) {
      this.id_super();
      ((List)this.id_break[id_protected[7]]).add(var1);
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_super();

      for (rrlg_3 var3 : (Iterable<rrlg_3>)(List)this.id_break[id_protected[5]]) {
         var3.aK_();
         var3.id_protected();
      }

      super.id_throws(var1);
   }

   private static void id_continue() {
      id_throws = new String[]{new String("Auto Use"), new String("Автоматически использует\nпредметы в нужный момент")};
   }

   private static void id_new() {
      id_protected = new short[]{3, 0, 0, 0, 0, 0, 0, 0};
   }

   private void id_super() {
      if (this.id_break == null) {
         this.id_break = new Object[1];
      }
   }
}
