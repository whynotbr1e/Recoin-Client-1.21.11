// Deobfuscated: rrvb_1 -> ThemeType | Theme variant [Core] (Celestial Beta 1.16.5)
package celestial.core;

import java.util.function.Function;
import celestial.rrIk_1;
import celestial.rrIz_1;
import celestial.rrvP;

public enum ThemeType {
   CLIENT,
   CUSTOM;

   ThemeType() {}

   private static boolean[] booleans5969a4913d2033e8a6ff59f1ab73faf8;
   public Object[] fields5969a4913d2033e8a6ff59f1ab73faf8;
   public static Object[] staticFields5969a4913d2033e8a6ff59f1ab73faf8;
   private static byte[] bytes5969a4913d2033e8a6ff59f1ab73faf8;
   private static String[] strings5969a4913d2033e8a6ff59f1ab73faf8;
   private static short[] shorts5969a4913d2033e8a6ff59f1ab73faf8;

   private static void id_byte() {
      shorts5969a4913d2033e8a6ff59f1ab73faf8 = new short[]{2, 0, 1, 0, 0, 0, 8, 3, 4, 9, 0, 8, 9, 0, 1};
   }

   public void initRrvb(Function<Integer, Integer> var3) {
      this.id_private();
      Function var8 = var3;
      this.fields5969a4913d2033e8a6ff59f1ab73faf8[shorts5969a4913d2033e8a6ff59f1ab73faf8[5]] = var8;
   }

   private static void ntfClinit() {
      id_break();
      id_throws();
      id_byte();
      id_case();
      id_protected();
   }
   static {
      ntfClinit();
   }

   private static int id_class(int var0) {
      return Integer.rotateLeft(var0, 16) ^ -329084632;
   }

   public static ThemeType id_class(String var0) {
      String var1 = var0;
      byte var2 = bytes5969a4913d2033e8a6ff59f1ab73faf8[0];
      switch (var1.hashCode()) {
         case -1463517642:
            if (var1.equals(strings5969a4913d2033e8a6ff59f1ab73faf8[1])) {
               var2 = (byte)(booleans5969a4913d2033e8a6ff59f1ab73faf8[1] ? 1 : 0);
            }
            break;
         case 1992409501:
            if (var1.equals(strings5969a4913d2033e8a6ff59f1ab73faf8[0])) {
               var2 = (byte)(booleans5969a4913d2033e8a6ff59f1ab73faf8[0] ? 1 : 0);
            }
      }
      return switch (var2) {
         case 0 -> (ThemeType)staticFields5969a4913d2033e8a6ff59f1ab73faf8[shorts5969a4913d2033e8a6ff59f1ab73faf8[1]];
         case 1 -> (ThemeType)staticFields5969a4913d2033e8a6ff59f1ab73faf8[shorts5969a4913d2033e8a6ff59f1ab73faf8[2]];
         default -> (ThemeType)staticFields5969a4913d2033e8a6ff59f1ab73faf8[shorts5969a4913d2033e8a6ff59f1ab73faf8[3]];
      };
   }

   private static long id_class(long var0) {
      return Long.rotateLeft(var0, 32) ^ -8938758608791855950L;
   }

   public Function<Integer, Integer> id_class() {
      return (Function<Integer, Integer>)this.fields5969a4913d2033e8a6ff59f1ab73faf8[shorts5969a4913d2033e8a6ff59f1ab73faf8[4]];
   }

   private static void id_break() {
      booleans5969a4913d2033e8a6ff59f1ab73faf8 = new boolean[]{false, true, false, true, false, false, true, true, true};
   }

   private static void id_throws() {
      strings5969a4913d2033e8a6ff59f1ab73faf8 = new String[]{new String("Клиентский"), new String("Кастомный"), new String("CLIENT"), new String("CUSTOM")};
   }

   private static void id_case() {
      bytes5969a4913d2033e8a6ff59f1ab73faf8 = new byte[]{-1, 2, 2, 3};
   }

   private static void id_protected() {
      CLIENT.initRrvb(
         var0x -> {
            rrvP var1 = ((ThemeManager)ThemeManager.staticFieldsc3c8b26240a53959b0b3ce0fbbe0f311[shorts5969a4913d2033e8a6ff59f1ab73faf8[10]]).id_break();
            return ColorHelper.id_class(
               (Integer)ClickGuiTheme.id_class[shorts5969a4913d2033e8a6ff59f1ab73faf8[11]],
               var0x,
               var1.id_class(),
               var1.id_break(),
               ((rrIk_1)ClickGuiTheme.id_class[shorts5969a4913d2033e8a6ff59f1ab73faf8[12]]).id_class()
            );
         }
      );
      CUSTOM.initRrvb(
         var0x -> ColorHelper.id_class(
            (Integer)ClickGuiTheme.id_class[shorts5969a4913d2033e8a6ff59f1ab73faf8[6]],
            var0x,
            (Integer)((rrIz_1)ClickGuiTheme.id_class[shorts5969a4913d2033e8a6ff59f1ab73faf8[7]]).id_byte(),
            (Integer)((rrIz_1)ClickGuiTheme.id_class[shorts5969a4913d2033e8a6ff59f1ab73faf8[8]]).id_byte(),
            ((rrIk_1)ClickGuiTheme.id_class[shorts5969a4913d2033e8a6ff59f1ab73faf8[9]]).id_class()
         )
      );
      Object[] var0 = new Object[]{CLIENT, CUSTOM, null};
      var0[2] = new ThemeType[]{CLIENT, CUSTOM};
      staticFields5969a4913d2033e8a6ff59f1ab73faf8 = var0;
   }

   private void id_private() {
      if (this.fields5969a4913d2033e8a6ff59f1ab73faf8 == null) {
         this.fields5969a4913d2033e8a6ff59f1ab73faf8 = new Object[(booleans5969a4913d2033e8a6ff59f1ab73faf8[8] ? 1 : 0)];
         Object[] var1 = this.fields5969a4913d2033e8a6ff59f1ab73faf8;
      }
   }
}
