package ru.recoin.common.util.wardentest;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

public final class Class_da402f91 {
   public static List<WeakReference<Runnable>> 字廲 = new ArrayList<>();

   public static synchronized void 方嫗(Runnable var0) {
      字廲.removeIf(var0x -> var0x.get() == null);
      字廲.add(new WeakReference<>(var0));
   }

   public static synchronized void 方嫘() {
      for (WeakReference var1 : 字廲) {
         Runnable var2 = (Runnable)var1.get();
         if (var2 != null) {
            var2.run();
         }
      }
   }
}
