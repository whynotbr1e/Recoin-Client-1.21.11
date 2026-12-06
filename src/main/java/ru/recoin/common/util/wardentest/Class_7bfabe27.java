package ru.recoin.common.util.wardentest;

import java.util.Locale;

public final class Class_7bfabe27 {
   public static boolean 方幑譡(Class_a61ad381 var0, String var1) {
      
      if (Class_a61ad381.方嘉(var1)) {
         String var2 = var1.strip();
         return var0.字女.putIfAbsent(var2.toLowerCase(Locale.ROOT), var2) == null;
      } else {
         return false;
      }
   }
}
