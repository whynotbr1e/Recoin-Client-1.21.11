package ru.recoin.common.util.wardentest;

public final class Class_214346eb {
   public volatile long 字撗 = System.currentTimeMillis();

   public void 方怈() {
      this.字撗 = System.currentTimeMillis();
   }

   public void 方怉(long var1) {
      this.字撗 = System.currentTimeMillis() - var1;
   }

   public void 方怊(long var1) {
      this.字撗 = var1;
   }

   public long 方怆() {
      return this.字撗;
   }

   public boolean 方怄(long var1) {
      return this.方怅() >= var1;
   }

   public int 方怅() {
      return Math.toIntExact(Math.min(System.currentTimeMillis() - this.字撗, 999999999L));
   }

   public boolean 方怃(long var1) {
      if (this.方怄(var1)) {
         this.方怈();
         return true;
      } else {
         return false;
      }
   }

   public boolean 方怇() {
      return this.字撗 <= System.currentTimeMillis();
   }
}
