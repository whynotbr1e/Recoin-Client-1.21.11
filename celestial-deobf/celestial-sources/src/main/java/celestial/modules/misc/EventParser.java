// Deobfuscated: rrHf_1 -> EventParser | Event Parser [Misc] (Celestial Beta 1.16.5)
package celestial.modules.misc;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import celestial.core.Category;
import celestial.core.EventTarget;
import celestial.core.MinecraftAccessor;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.Aw_1;
import celestial.Bn_1;
import celestial.Bp_1;
import celestial.Bt_1;
import celestial.By_1;
import celestial.j_1;
import celestial.rVi_1;
import celestial.rgF_2;
import celestial.rgN_2;
import celestial.rgl_3;
import celestial.rgp_3;
import celestial.rgv_3;
import celestial.rgy_3;
import celestial.rja_3;
import celestial.rqR_2;
import celestial.rrHj_1;
import celestial.rrIQ;
import celestial.rrIk_1;
import celestial.rrIm_1;
import celestial.rrfp_3;
import celestial.rrfu_3;
import celestial.rrjD_2;
import celestial.rrja_3;
import celestial.rrje_3;
import celestial.rrtd_3;
import celestial.rrth_3;

public class EventParser extends Module implements rrja_3 {
   private static boolean[] id_byte;
   private static long[] id_protected;
   private static byte[] id_throws;
   private static float[] id_catch;
   public Object[] id_break;
   private static String[] id_private;
   private static short[] id_implements;

   private void id_byte(rrjD_2 var1, boolean var2) {
      this.id_while();
      boolean var3 = ((rrje_3)rrje_3.staticFields67a5399629443d9d93e54c2de6d74063[id_implements[20]]).id_class(var1, var2);
      if (var3) {
         ((Map)this.id_break[id_implements[21]]).put(var1.id_byte(), rqR_2.id_break());
      }
   }

   public EventParser() {
      super(id_private[0], id_private[1], (Category)Category.staticFieldse67813cd60183787b1de54ac6b91c916[id_implements[0]]);
      this.id_while();
      ConcurrentHashMap var5 = new ConcurrentHashMap();
      this.id_break[id_implements[1]] = var5;
      String var10003 = id_private[2];
      String var10004 = id_private[3];
      String[] var10005 = new String[id_throws[0]];
      var10005[(id_byte[0] ? 1 : 0)] = id_private[4];
      var10005[(id_byte[1] ? 1 : 0)] = id_private[5];
      rrIQ var6 = new rrIQ(var10003, var10004, var10005);
      this.id_break[id_implements[2]] = var6;
      rrIk_1 var7 = new rrIk_1(id_private[6], id_byte[2]).id_class(id_private[7], (var1, var2) -> {
         this.id_while();
         ((Map)this.id_break[id_implements[26]]).clear();
      });
      this.id_break[id_implements[3]] = var7;
      rrIm_1 var8 = new rrIm_1(id_private[8], id_catch[0], id_catch[1], id_catch[2], id_catch[3]).id_class(() -> {
         this.id_while();
         return ((rrIk_1)this.id_break[id_implements[25]]).id_class();
      });
      this.id_break[id_implements[4]] = var8;
      Setting[] var10001 = new Setting[id_throws[1]];
      var10001[(id_byte[3] ? 1 : 0)] = (rrIQ)this.id_break[id_implements[5]];
      var10001[(id_byte[4] ? 1 : 0)] = (rrIk_1)this.id_break[id_implements[6]];
      var10001[id_throws[2]] = (rrIm_1)this.id_break[id_implements[7]];
      this.id_class(var10001);
      ((rrje_3)rrje_3.staticFields67a5399629443d9d93e54c2de6d74063[id_implements[8]]).id_class(this);
   }

   private static void ntfClinit() {
      id_return();
      id_else();
      id_this();
      id_try();
      id_goto();
      id_public();
   }

   static {
      ntfClinit();
   }

   private static void id_this() {
      id_protected = new long[]{1000L};
   }

   @Override
   public void id_class(rrjD_2 var1, boolean var2) {
      this.id_while();
      if (var2) {
         ((Map)this.id_break[id_implements[15]]).remove(var1.id_byte());
      }
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -1013792026;
   }

   private void id_class(Bt_1 var1) {
      if (var1 instanceof Bn_1 var2) {
         String var3 = var2.id_throws();
         String var4 = var2.id_protected();
         Aw_1 var5 = var2.id_byte();
         rja_3 var6 = var2.e_();
         rrjD_2 var7 = new rrjD_2(var3, var6.id_else(), rrfp_3.id_throws());
         if (this.id_continue()) {
            this.id_byte(var7, id_byte[5]);
         } else if (this.id_new()) {
            rgN_2 var8 = new rgN_2("Событие: " + rgF_2.RED + var4);
            if (var2 instanceof By_1 var9) {
               String var10 = var9.id_class();
               if (var10 != null) {
                  var8.id_break("\nУровень лута: " + rgF_2.RED + var10);
               }
            }

            if (var5 != null) {
               var8.id_break("\nПризвал: " + rgF_2.RED + var5.id_class().getName());
            }

            var8.id_break("\nКоординаты: " + rgF_2.RED + var6.b_() + " " + var6.c_() + " " + var6.d_());
            rVi_1 var11 = rgv_3.id_class(
               new rgN_2("Нажмите, чтобы добавить путь к событию " + rgF_2.RED + "'" + var3 + "'"),
               new rgy_3(rgp_3.id_class, var8),
               new rgl_3(() -> this.id_byte(var7.id_class(), id_byte[8]))
            );
            rrfu_3.id_class(var11.id_break(rgF_2.GRAY));
         }
      } else {
         ((rrth_3)rrth_3.staticFields39e3fc1d50923a0b997a92f976964031[id_implements[17]])
            .id_class(new rrtd_3(this.id_final(), "Добавлено новое событие '" + var1.id_throws() + "'", id_implements[18]));
      }

      MinecraftAccessor.a_(rrfu_3.id_class(this) + "Добавлено новое событие '" + var1.id_throws() + "'", id_byte[6]);
   }

   @EventTarget
   public void id_class(Bp_1 var1) {
      Bt_1 var2 = var1.id_break();
      if (var2 != null) {
         switch (((int[])rrHj_1.id_class[id_implements[9]])[var1.id_class().ordinal()]) {
            case 1:
               this.id_class(var2);
               break;
            case 2:
               this.id_break(var2);
         }
      }
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 2001495852254837809L;
   }

   @EventTarget
   public void id_class(j_1 var1) {
      this.id_while();
      if (((rrIk_1)this.id_break[id_implements[10]]).id_class() && !((Map)this.id_break[id_implements[11]]).isEmpty()) {
         int var2 = ((Float)((rrIm_1)this.id_break[id_implements[12]]).id_byte()).intValue();
         long var3 = rqR_2.id_break();
         long var5 = var2 * id_throws[3] * id_protected[0];
         ((Map)this.id_break[id_implements[13]]).entrySet().removeIf(var4 -> {
            long var5x = var3 - (Long)((Map.Entry)var4).getValue();
            if (var5x >= var5) {
               ((rrje_3)rrje_3.staticFields67a5399629443d9d93e54c2de6d74063[id_implements[24]]).id_break((String)((Map.Entry)var4).getKey(), id_byte[9]);
               return id_byte[10];
            } else {
               return id_byte[11];
            }
         });
      }
   }

   private void id_break(Bt_1 var1) {
      ((rrje_3)rrje_3.staticFields67a5399629443d9d93e54c2de6d74063[id_implements[19]]).id_break(var1.id_throws(), id_byte[7]);
   }

   @Override
   public void id_throws(boolean var1) {
      this.id_while();
      super.id_throws(var1);
      ((Map)this.id_break[id_implements[14]]).clear();
   }

   private static void id_goto() {
      id_catch = new float[]{10.0F, 1.0F, 30.0F, 1.0F};
   }

   public boolean id_continue() {
      this.id_while();
      return ((String)((rrIQ)this.id_break[id_implements[22]]).id_byte()).equals(id_private[9]);
   }

   private static void id_else() {
      id_private = new String[]{
         new String("Event Parser"),
         new String("Отслеживает появление событий\nи устанавливает путь к ним"),
         new String("Режим"),
         new String("Автоматический"),
         new String("Автоматический"),
         new String("Ручной"),
         new String("Автоматически удалять\nточку через время"),
         new String("auto_remove"),
         new String("Минут для удаления"),
         new String("Автоматический"),
         new String("Ручной")
      };
   }

   public boolean id_new() {
      this.id_while();
      return ((String)((rrIQ)this.id_break[id_implements[23]]).id_byte()).equals(id_private[10]);
   }

   private static void id_return() {
      id_byte = new boolean[]{false, true, true, false, true, true, false, true, true, true, true, false};
   }

   @Override
   public void id_super() {
      this.id_while();
      ((Map)this.id_break[id_implements[16]]).clear();
   }

   private static void id_try() {
      id_implements = new short[]{4, 0, 1, 2, 3, 1, 2, 3, 0, 0, 2, 0, 3, 0, 0, 0, 0, 0, 5000, 0, 0, 0, 1, 1, 0, 2, 0};
   }

   private void id_while() {
      if (this.id_break == null) {
         this.id_break = new Object[4];
      }
   }

   private static void id_public() {
      id_throws = new byte[]{2, 3, 2, 60, 4};
   }
}
