package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.List;

public final class Class_b29ca868 {
   public Class_214346eb 字撘 = new Class_214346eb();
   public List<Class_05454999> 字撙 = new ArrayList<>();
   public int 字撚;
   public int 字撛;

   public void 方怋(Runnable var1) {
      if (!this.字撙.isEmpty()) {
         this.方怌(var1, 1);
      } else {
         this.方怌(var1, 0);
      }
   }

   public void 方怌(Runnable var1, int var2) {
      this.字撛 = Math.max(this.字撛, this.字撚) + var2;
      this.字撙.add(new Class_05454999(this.字撛, var1));
   }

   public void 方怐() {
      if (!this.字撙.isEmpty()) {
         this.字撙.removeIf(this::方怎);
         this.字撚++;
         this.字撘.方怈();
      }
   }

   public void 方怏() {
      this.字撚 = 0;
      this.字撛 = 0;
      this.字撙.clear();
   }

   public boolean 方怍() {
      return this.字撙.isEmpty();
   }

   public boolean 方怎(Class_05454999 var1) {
      if (var1.tick() <= this.字撚) {
         var1.action().run();
         return true;
      } else {
         return false;
      }
   }
}
