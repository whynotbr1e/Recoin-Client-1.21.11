// Deobfuscated: rrZe_1 -> GuiComponent | GUI component base [Core] (Celestial Beta 1.16.5)
package celestial.core;

import celestial.Ml_1;
import celestial.rdn_3;
import celestial.rrZN;
import celestial.rrZT;
import celestial.rrtu_3;
import celestial.rruv_1;
public abstract class GuiComponent implements MinecraftAccessor {
   private static boolean[] id_class;

   public rdn_3 id_byte() {
      return null;
   }

   private static void ntfClinit() {
      id_break();
   }

   static {
      ntfClinit();
   }

   public boolean id_class(char var1, int var2) {
      return id_class[6];
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -2008534072;
   }

   public boolean id_class(rrtu_3 var1, int var2, int var3, int var4, boolean var5) {
      boolean var6 = this.id_class() instanceof rrZT var7 && var7.id_case().id_finally() ? id_class[0] : id_class[1];
      return this.id_protected().id_break(var2, var3) && !var6 ? id_class[2] : id_class[3];
   }

   public void id_class(Ml_1 var1, rrtu_3 var2, int var3, int var4, rruv_1 var5, boolean var6, boolean var7) {
   }

   public boolean id_class(int var1, int var2, int var3) {
      return id_class[5];
   }

   public void id_class(Category var1, Category var2) {
   }

   public boolean id_class(rrtu_3 var1, int var2, int var3, double var4, boolean var6, boolean var7) {
      return id_class[4];
   }

   public abstract rrZN id_class();

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ 4395724268278196479L;
   }

   public void id_break(int var1, int var2, int var3) {
   }

   public void id_break(Ml_1 var1, rrtu_3 var2, int var3, int var4, rruv_1 var5, boolean var6, boolean var7) {
   }

   private static void id_break() {
      id_class = new boolean[]{true, false, true, false, true, false, false};
   }

   public abstract rruv_1 id_protected();

   public void id_final() {
   }

   public void am_() {
   }

   public void an_() {
   }

   public void al_() {
   }
}
