// Deobfuscated: rrIW -> GroupSetting | Group setting [Core] (Celestial Beta 1.16.5)
package celestial.core;

import java.util.ArrayList;
import java.util.List;

public class GroupSetting extends Setting {
   private static boolean[] id_break;

   public GroupSetting(String var1, Setting... var2) {
      super(var1, new ArrayList<>(List.of(var2)));
   }

   private static void ntfClinit() {
      id_class();
   }

   static {
      ntfClinit();
   }

   public void id_class(Setting var1) {
      List list = (List)this.id_byte();
      if (list != null) {
         list.add(var1);
      }
   }

   private static void id_class() {
      id_break = new boolean[]{true, false, false};
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ 1116085572;
   }

   public void id_class(Setting... var1) {
      Setting[] var2 = var1;
      int var3 = var2.length;

      for (int var4 = (id_break[2] ? 1 : 0); var4 < var3; var4++) {
         Setting var5 = var2[var4];
         this.id_class(var5);
      }
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -1269229668225156864L;
   }

   @Override
   public boolean id_private() {
      List<Setting> var1 = (List<Setting>)this.id_byte();
      return !super.id_private() || !var1.isEmpty() && !var1.stream().anyMatch(Setting::id_private) ? id_break[1] : id_break[0];
   }
}
