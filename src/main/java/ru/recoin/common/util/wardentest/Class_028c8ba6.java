package ru.recoin.common.util.wardentest;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.util.Formatting;

public record Class_028c8ba6(int seconds, boolean opened, int closing_seconds) {
   public static Pattern clock_time = Pattern.compile("(?<![0-9])([0-9]{1,5})\\s*:\\s*([0-9]{1,2})(?![0-9])");
   public static Pattern duration_time = Pattern.compile(
      "(?iu)(?<![0-9])(?:([0-9]{1,5})\\s*мин(?:ут[а-я]*)?\\s*)?([0-9]{1,5})\\s*(?:сек(?:унд[а-я]*)?|s)(?![\\p{L}\\p{N}_])"
   );

   public static Class_028c8ba6 read(List<String> var0) {
      boolean var1 = false;
      int var2 = -1;
      int var3 = -1;

      for (String var5 : var0) {
         String var6 = Formatting.strip(var5);
         if (var6 != null) {
            String var7 = var6.toLowerCase(Locale.ROOT);
            var1 |= var7.contains("сундук открыт") || var7.contains("закроется");
            if (!var7.contains("испытани")) {
               int var8 = nx22ec770b(var6);
               if (!var7.contains("закроется")) {
                  if (var2 < 0) {
                     var2 = var8;
                  }
               } else {
                  var3 = var8;
               }
            }
         }
      }

      return var2 < 0 && !var1 ? null : new Class_028c8ba6(var2, var1, var3);
   }

   public static int nx22ec770b(String var0) {
      Matcher var1 = clock_time.matcher(var0);
      if (!var1.find()) {
         Matcher var4 = duration_time.matcher(var0);
         return !var4.find() ? -1 : duration(var4.group(1) != null ? Integer.parseInt(var4.group(1)) : 0, Integer.parseInt(var4.group(2)));
      } else {
         int var2 = Integer.parseInt(var1.group(1));
         int var3 = Integer.parseInt(var1.group(2));
         return var3 >= 60 ? -1 : duration(var2, var3);
      }
   }

   public static int duration(int var0, int var1) {
      long var2 = var0 * 60L + var1;
      return var2 > 2147483L ? -1 : (int)var2;
   }

   public int seconds() {
      return this.seconds;
   }
}
