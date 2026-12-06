// Deobfuscated: rrHp_1 -> ClanUpgrader | Clan Upgrader [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.Module;
import celestial.Aq_1;
import celestial.Ax_1;
import celestial.Ph_1;
import celestial.Y;
import celestial.cb_3;
import celestial.gm_3;
import celestial.q_1;
import celestial.rZM;
import celestial.rZb_1;
import celestial.rZx_1;
import celestial.rdy_3;
import celestial.rfH_2;
import celestial.rff_3;
import celestial.rfl_3;
import celestial.rhz_3;
import celestial.rjC_2;
import celestial.rjM_2;
import celestial.rpm_3;
import celestial.rpr_3;
import celestial.rrTI;
import celestial.rrTT;
import celestial.rrTp_1;
import celestial.rrfY_2;
import celestial.rrfo_3;
import celestial.rrfu_3;
import celestial.rrnF_2;
import celestial.rrth_3;
import celestial.rrtx_3;
import celestial.xc_3;
import celestial.xu_3;

public class ClanUpgrader extends Module implements rrnF_2 {
   private static byte[] id_protected;
   private static String[] id_throws;
   private static boolean[] id_catch;
   private static double[] id_private;
   private static short[] id_implements;
   public static Object[] id_break;
   private static float[] id_finally;
   public Object[] id_byte;

   public ClanUpgrader() {
      super(id_throws[0], id_throws[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_implements[0]]);
      this.id_this();
      rrTT var5 = new rrTT(this);
      this.id_byte[id_implements[1]] = var5;
   }

   private static void ntfClinit() {
      id_while();
      id_return();
      id_public();
      id_goto();
      id_instanceof();
      id_super();
      id_else();
   }

   static {
      ntfClinit();
   }

   private void id_this() {
      if (this.id_byte == null) {
         this.id_byte = new Object[1];
      }
   }

   private void id_class(rff_3 var1, rpm_3 var2) {
      ((Ax_1)id_import.id_class[id_implements[21]]).id_package();
      ((Ax_1)id_import.id_class[id_implements[22]])
         .id_break((cb_3)id_import.id_class[id_implements[23]], (gm_3)id_import.id_class[id_implements[24]], var2, var1);
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -596591421;
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -4343885293657940403L;
   }

   @Override
   public void id_class(boolean var1) {
      if (this.id_try() == id_protected[5]) {
         this.id_new();
      } else {
         super.id_class(var1);
      }
   }

   @EventTarget
   public void id_class(q_1 var1) {
      this.id_this();
      if (var1.id_class() == (Y)Y.staticFields22c81230f53b33f2a682b4198db24cc4[id_implements[2]]) {
         int var2 = this.id_try();
         if (var2 == id_protected[0]) {
            ((rrTT)this.id_byte[id_implements[3]]).id_final();
            return;
         }

         Set var3 = this.id_continue();
         if (!var3.isEmpty()) {
            rfH_2 var4 = (rfH_2)var3.iterator().next();
            ((rrTT)this.id_byte[id_implements[4]]).id_class(var4, (rrTI)rrTI.staticFields26dd9f437bcd34c68d5b38988a1a3f7f[id_implements[5]]);
         } else {
            ((rrTT)this.id_byte[id_implements[6]])
               .id_class(((cb_3)id_import.id_class[id_implements[7]]).Bs(), (rrTI)rrTI.staticFields26dd9f437bcd34c68d5b38988a1a3f7f[id_implements[8]]);
         }

         if (((cb_3)id_import.id_class[id_implements[9]]).id_return()) {
            return;
         }

         if (Ph_1.id_class(
               (cb_3)id_import.id_class[id_implements[10]],
               ((rrTT)this.id_byte[id_implements[11]]).id_byte(),
               ((Ax_1)id_import.id_class[id_implements[12]]).id_byte()
            ) instanceof rff_3 var5
            && var5.id_byte() == rjM_2.BLOCK) {
            rpr_3 var6 = var5.id_break();
            if (var6 == rpr_3.UP) {
               rfH_2 var7 = var5.id_class();
               xc_3 var8 = ((gm_3)id_import.id_class[id_implements[13]]).id_byte(var7);
               if (var8.id_catch()) {
                  return;
               }

               boolean var9 = id_catch[0];
               if (var2 >= 0) {
                  rrfo_3.id_class(var2);
                  var9 = id_catch[1];
               }

               ((Aq_1)((cb_3)id_import.id_class[id_implements[14]]).id_break[id_implements[15]])
                  .id_break(new rZx_1(var2 == id_protected[1] ? rpm_3.OFF_HAND : rpm_3.MAIN_HAND, var5));
               ((Aq_1)((cb_3)id_import.id_class[id_implements[16]]).id_break[id_implements[17]])
                  .id_break(new rZb_1(rZM.START_DESTROY_BLOCK, var7.id_final(), var6));
               ((cb_3)id_import.id_class[id_implements[18]]).id_class(rpm_3.MAIN_HAND);
               if (var9) {
                  rrfo_3.id_class(((rhz_3)((cb_3)id_import.id_class[id_implements[19]]).id_implements[id_implements[20]]).id_protected);
               }
            }
         }
      }
   }

   @Override
   public float id_break() {
      return id_finally[0];
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_this();
      super.id_throws(var1);
      ((rrTT)this.id_byte[id_implements[28]]).id_final();
   }

   @Override
   public rrTp_1 id_catch() {
      return (rrTp_1)rrTp_1.staticFields0bf0cd3d5fc6358ba8402b11be019aa4[id_implements[31]];
   }

   private static void id_goto() {
      id_private = new double[]{1.0};
   }

   private Set<rfH_2> id_continue() {
      Stream var1 = ((gm_3)id_import.id_class[id_implements[25]])
         .id_break(
            (cb_3)id_import.id_class[id_implements[26]],
            ((cb_3)id_import.id_class[id_implements[27]]).rN().id_class(id_private[0]),
            (var0, var1x) -> ((Predicate)id_break[id_implements[32]]).test(var0)
         );
      return (Set<rfH_2>)(Set<?>)var1.<rfl_3>map(x -> ((rjC_2)x).id_class()).map(x -> new rfH_2((rfl_3)x)).collect(Collectors.toSet());
   }

   private static void id_else() {
      Object[] var0 = new Object[]{
         (Predicate<xc_3>)var0x -> var0x.id_catch() || var0x.id_break() != xu_3.rR && var0x.id_break() != xu_3.ra ? id_catch[4] : id_catch[3]
      };
      id_break = var0;
   }

   private static void id_instanceof() {
      id_finally = new float[]{-1.0F, -1.0F};
   }

   private void id_new() {
      String var1 = id_throws[2];
      rrfu_3.id_byte(rrfu_3.id_class(this) + var1);
      ((rrth_3)rrth_3.staticFields39e3fc1d50923a0b997a92f976964031[id_implements[29]]).id_class(new rrtx_3(this.id_final(), var1, id_implements[30]));
      this.id_byte(id_catch[2]);
   }

   private static void id_return() {
      id_throws = new String[]{
         new String("Clan Upgrader"), new String("Помогает в улучшении клана на\nFuntime"), new String("Нет факелов или редстоуна в хотбаре")
      };
   }

   private static void id_super() {
      id_protected = new byte[]{-1, -3, -1, -1, -1, -1};
   }

   private int id_try() {
      int var1 = rrfY_2.id_break(rdy_3.Pu);
      int var2 = rrfY_2.id_break(rdy_3.hD);
      if (var1 != id_protected[2]) {
         return var1;
      } else {
         return var2 != id_protected[3] ? var2 : id_protected[4];
      }
   }

   private static void id_while() {
      id_catch = new boolean[]{false, true, false, true, false, false, true, true};
   }

   private static void id_public() {
      id_implements = new short[]{4, 0, 0, 0, 0, 0, 0, 57, 0, 57, 57, 0, 55, 56, 57, 0, 57, 0, 57, 57, 1, 55, 55, 57, 56, 56, 57, 57, 0, 0, 2000, 0, 0};
   }

   @Override
   public float id_private() {
      return id_finally[1];
   }
}
