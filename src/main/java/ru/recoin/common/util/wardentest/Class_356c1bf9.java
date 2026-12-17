package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Class_356c1bf9 {
   public static final float 字悱 = 4.0F;
   public static final float 字悲 = 1.0F;
   public static final float 字悳 = 0.0F;
   public static Logger 字悴 = LoggerFactory.getLogger("recoin/auto-warden");
   public static List<Long> 字悵 = new ArrayList<>();
   public static List<Long> 字悶 = new ArrayList<>();
   public static long 字悷;
   public static long 字悸;
   public Class_214346eb 字悹 = new Class_214346eb();
   public Class_214346eb 字悺 = new Class_214346eb();
   public Class_1f5dd709 字悻 = Class_1f5dd709.unknown;
   public boolean 字悼;
   public String 字悽 = "";
   public boolean 字悾;
   public Class_028c8ba6 字悿;
   public boolean 字惀;
   public boolean 字惁;
   public boolean 字惂;
   public boolean 字惃;
   public boolean 字惄;
   public int 字情;
   public boolean 字惆;
   public long 字惇;
   public int 字惈;
   public int 字惉 = -1;
   public int 字惊 = -1;
   public int 字惋;
   public long 字惌;
   public long 字惍;

   public static void 方屏() {
      字悵.clear();
      字悶.clear();
      字悷 = 0L;
      字悸 = 0L;
   }

   public static long 方屌() {
      return 字悷;
   }

   public static long 方屓(List<Long> var0, long var1, long var3) {
      if (var1 < 30000L) {
         return var3;
      }

      if (var1 <= 7200000L) {
         if (var0.size() == 9) {
            var0.removeFirst();
         }

         var0.add(var1);
         ArrayList var5 = new ArrayList(var0);
         var5.sort(null);
         return (Long)var5.get(var5.size() / 2);
      } else {
         return var3;
      }
   }

   public float 方屚() {
      return -this.字悹.方怅() / 1000.0F;
   }

   public boolean 方屆() {
      return this.字惆;
   }

   public boolean 方屝() {
      return !this.方屇() ? false : this.方屚() > 0.0F;
   }

   public void 方屖(boolean var1, String var2, boolean var3) {
      if (!var1) {
         if (var3 && !this.字惆) {
            this.字惆 = true;
            this.字悼 = false;
            字悴.info("Сундук {}: вблизи на месте «{}», контейнера здесь нет", this.字悽, var2);
         }
      } else {
         this.字惆 = false;
      }

      if (var1 != this.字惄) {
         字悴.info("Сундук {}: блок на месте теперь «{}» (был контейнером: {})", new Object[]{this.字悽, var2, this.字惄});
         this.字惄 = var1;
         if (var1 && !this.字悾) {
            this.字悼 = true;
         }
      }
   }

   public void 方屒() {
      this.字悼 = false;
      this.字悾 = true;
   }

   public long 方屘() {
      return this.字悹.方怆();
   }

   public void 方屛(long var1) {
      if (!this.字惁) {
         this.字悹.方怊(var1);
         this.字惁 = true;
         this.字悼 = true;
         this.字悻 = Class_1f5dd709.waiting;
      }
   }

   public boolean 方屐() {
      return this.字惁;
   }

   public boolean 方屙() {
      return this.字悿 == null ? false : !this.字悺.方怄(3000L);
   }

   public boolean 方屇() {
      return !this.字悾
         && !this.字惆
         && (this.字悼 || this.方屚() > 0.0F)
         && !this.字惀
         && this.方屐()
         && (this.字悻 == Class_1f5dd709.waiting || this.字悻 == Class_1f5dd709.ready);
   }

   public boolean 方屋() {
      if (!this.方届()) {
         return false;
      }

      if (!this.字惂) {
         if (this.方屚() <= -0.0F) {
            return true;
         }
      } else {
         if (!this.字悺.方怄(250L)) {
            return false;
         }

         if (this.方屚() <= -0.0F) {
            return true;
         }
      }

      return false;
   }

   public boolean 方屉() {
      return !this.方届() ? false : this.方屚() < 4.0F;
   }

   public boolean 方届() {
      return !this.方屇() ? false : !this.方屔();
   }

   public void 方屑() {
      if (this.字悼) {
         if (!this.字悾) {
            if (!this.方屙()) {
               if (!this.字惁) {
                  if (++this.字情 >= 2) {
                     this.字情 = 0;
                     字悴.info("Сундук {}: дважды осмотрен без таймера, считаю готовым к луту", this.字悽);
                     this.字悹.方怊(System.currentTimeMillis());
                     this.字惁 = true;
                     this.字惀 = false;
                     this.字惃 = false;
                     this.字惍 = 0L;
                     this.字惇 = 0L;
                     this.字惈++;
                     this.字悻 = Class_1f5dd709.ready;
                  }
               } else if ((this.字惀 || !(this.方屚() > 0.0F)) && ++this.字情 >= 2) {
                  this.字情 = 0;
                  字悴.info("Сундук {}: дважды осмотрен без таймера, считаю готовым к луту", this.字悽);
                  this.字悹.方怊(System.currentTimeMillis());
                  this.字惁 = true;
                  this.字惀 = false;
                  this.字惃 = false;
                  this.字惍 = 0L;
                  this.字惇 = 0L;
                  this.字惈++;
                  this.字悻 = Class_1f5dd709.ready;
               }
            }
         }
      }
   }

   public void 方展(Class_028c8ba6 var1) {
      this.字情 = 0;
      this.字悺.方怈();
      long var2 = System.currentTimeMillis();
      boolean var4 = !var1.equals(this.字悿);
      boolean var5 = this.字悿 != null && this.字悿.opened();
      boolean var6 = this.字惀 || !this.字惁 || this.字惍 != 0L;
      this.字悿 = var1;
      if (!var1.opened()) {
         if (var1.seconds() >= 0) {
            if (!this.字惀 && var1.seconds() > 20 && this.字惁 && this.方屚() <= 0) {
               字悴.info("Сундук {}: снова таймер {} с — уже залутан, жду следующего открытия", this.字悽, var1.seconds());
               this.字悹.方怊(var2 + (var1.seconds() + 1L) * 1000L);
               this.字惂 = true;
               this.字惍 = this.字惇 = 0;
               this.字惃 = false;
               this.字惈++;
               this.字惋 = 0;
               this.字悻 = Class_1f5dd709.waiting;
               return;
            }
            if (var4) {
               long var7 = var2 + (var1.seconds() + 1L) * 1000L;
               if (this.字惀 || this.字惍 == 0L || var5 || var7 > this.字惍 + 3000L) {
                  if (!this.字惀 || var1.seconds() != 0 && (var5 || var7 > this.字惌 + 3000L)) {
                     this.字惂 = true;
                     if (this.字惇 == 0L) {
                        if (this.字惁 && var6 && !this.字惃) {
                           字悷 = 方屓(字悵, var7 - this.字悹.方怆(), 字悷);
                        }
                     } else {
                        字悸 = 方屓(字悶, var7 - this.字惇, 字悸);
                     }

                     this.字惇 = 0L;
                     if (var6 || Math.abs(var7 - this.字悹.方怆()) > 5000L) {
                        字悴.info(
                           "Сундук {}: таймер с таблички {} с (было {} с, новый цикл {}, прогноз {})",
                           new Object[]{this.字悽, var1.seconds(), !this.字惁 ? -1L : (this.字悹.方怆() - var2) / 1000L, var6, this.字惃}
                        );
                     }

                     this.字惃 = false;
                     this.字悹.方怊(var7);
                     this.字惁 = true;
                     this.字惍 = 0L;
                     if (var6) {
                        this.字惈++;
                        this.字惋 = 0;
                     }

                     this.字惀 = false;
                     this.字悻 = Class_1f5dd709.waiting;
                  }
               }
            } else {
               if (!this.字惀) {
                  this.字惂 = true;
                  if (var1.seconds() == 0 && this.字悹.方怆() < var2 + 50L) {
                     this.字悹.方怊(var2 + 50L);
                  }
               }
            }
         }
      } else {
         this.字惂 = false;
         if (!this.字惀) {
            if (!this.字惁) {
               this.字惈++;
            }

            if (var4 && var1.closing_seconds() >= 0) {
               this.字惍 = var2 + (var1.closing_seconds() + 1L) * 1000L;
            }

            this.字悹.方怊(!this.字惁 ? var2 : Math.min(this.字悹.方怆(), var2));
            this.字惁 = true;
            this.字悻 = Class_1f5dd709.ready;
         } else {
            if (var1.closing_seconds() >= 0) {
               this.字惌 = Math.max(this.字惌, var2 + (var1.closing_seconds() + 1L) * 1000L);
            }
         }
      }
   }

   public void 方屗() {
      if (this.字惂) {
         this.字惂 = false;
         if (!this.字惀 && this.字惁 && this.方屚() <= 1.2F) {
            this.字悹.方怊(System.currentTimeMillis());
            this.字悻 = Class_1f5dd709.ready;
         }
      }
   }

   public void 方屜() {
      long var1 = System.currentTimeMillis();
      boolean var3 = this.字惇 != 0L && 字悸 > 0L && this.字惇 + 字悸 > var1;
      if (this.字惀 && this.字惁 && (var3 || 字悷 > 0L) && this.字悼 && !this.方屙() && var1 >= this.字惌 + 3000L) {
         long var4 = !var3 ? this.字悹.方怆() : this.字惇 + 字悸;
         long var6 = Math.max(var1, this.字惌);
         if (var4 <= var6 && 字悷 > 0L) {
            var4 += ((var6 - var4) / 字悷 + 1L) * 字悷;
         }

         if (var4 <= var6) {
            return;
         }

         字悴.info("Сундук {}: прогноз следующего открытия через {} с (цикл {} с)", new Object[]{this.字悽, (var4 - var1) / 1000L, 字悷 / 1000L});
         this.字悹.方怊(var4);
         this.字惍 = 0L;
         this.字惀 = false;
         this.字惃 = true;
         this.字惈++;
         this.字悻 = Class_1f5dd709.waiting;
      }

      if (this.方屇()) {
         float var8 = this.方屚();
         if (!this.方屔()) {
            this.字悻 = !(var8 <= 0.0F) ? Class_1f5dd709.waiting : Class_1f5dd709.ready;
         } else {
            this.字惇 = this.字惍;
            this.方屍();
         }
      }
   }

   public void 方屍() {
      if (!this.字惀) {
         Logger var10000 = 字悴;
         Object[] var10002 = new Object[]{this.字悽, (this.字悹.方怆() - System.currentTimeMillis()) / 1000L, null};
         if (this.字惍 != 0L) {
            var10002[2] = (this.字惍 - System.currentTimeMillis()) / 1000L;
            var10000.info("Сундук {}: исключён до нового цикла (до открытия {} с, закрытие через {} с)", var10002);
         } else {
            var10002[2] = -1L;
            var10000.info("Сундук {}: исключён до нового цикла (до открытия {} с, закрытие через {} с)", var10002);
         }
      }

      this.字惂 = false;
      this.字惌 = Math.max(this.字惌, Math.max(this.字悹.方怆(), this.字惍));
      this.字惀 = true;
      this.字悻 = Class_1f5dd709.unavailable;
   }

   public int 方屈() {
      return this.字惈;
   }

   public boolean 方屎(int var1, boolean var2, boolean var3) {
      if (var3 && this.字惇 == 0L) {
         this.字惇 = System.currentTimeMillis();
      }

      if (var1 == this.字惈) {
         if (!var3) {
            if (this.字惊 != this.字惈) {
               this.字惊 = this.字惈;
               this.字惋 = 0;
            }

            if (++this.字惋 >= 2 || this.方屔()) {
               this.字惂 = false;
               this.字惌 = Math.max(this.字惌, Math.max(this.字悹.方怆(), this.字惍));
               this.字惀 = true;
               this.字悻 = Class_1f5dd709.unavailable;
            }
         } else {
            this.字惂 = false;
            this.字惋 = 0;
            this.字惌 = Math.max(this.字惌, Math.max(this.字悹.方怆(), this.字惍));
            this.字惀 = true;
            this.字悻 = Class_1f5dd709.looted;
         }
      }

      if (var2 && var1 > this.字惉) {
         this.字惉 = var1;
         return true;
      } else {
         return false;
      }
   }

   public boolean 方屔() {
      return this.字惍 == 0L ? false : System.currentTimeMillis() >= this.字惍;
   }
}
