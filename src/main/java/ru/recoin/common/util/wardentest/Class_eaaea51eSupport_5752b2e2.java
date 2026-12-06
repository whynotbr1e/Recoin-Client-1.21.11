package ru.recoin.common.util.wardentest;

public enum Class_eaaea51eSupport_5752b2e2 {
   IN_SINE,
   OUT_SINE,
   IN_OUT_SINE,
   IN_QUAD,
   OUT_QUAD,
   IN_OUT_QUAD,
   IN_CUBIC,
   OUT_CUBIC,
   IN_OUT_CUBIC,
   IN_QUART,
   OUT_QUART,
   IN_OUT_QUART,
   IN_QUINT,
   OUT_QUINT,
   IN_OUT_QUINT,
   IN_EXPO,
   OUT_EXPO,
   IN_OUT_EXPO,
   IN_CIRC,
   OUT_CIRC,
   IN_OUT_CIRC,
   IN_BACK,
   OUT_BACK,
   IN_OUT_BACK,
   IN_ELASTIC,
   OUT_ELASTIC,
   IN_OUT_ELASTIC,
   IN_BOUNCE,
   OUT_BOUNCE,
   IN_OUT_BOUNCE;

   public double apply(double var1) {
      double var3 = Class_eaaea51e.方姣(var1, 0.0, 1.0);
      if (var3 != 0.0 && var3 != 1.0) {
         int var5 = this.ordinal() / 3;
         int var6 = this.ordinal() % 3;
         if (var6 == 0) {
            return 方姯(var5, var3);
         } else if (var6 != 1) {
            return !(var3 < 0.5) ? 1.0 - 方姯(var5, 2.0 - var3 * 2.0) / 2.0 : 方姯(var5, var3 * 2.0) / 2.0;
         } else {
            return 1.0 - 方姯(var5, 1.0 - var3);
         }
      } else {
         return var3;
      }
   }

   public static double 方姯(int var0, double var1) {
      int var3 = var0;
      return var3 != 0
         ? (
            var3 == 1 || var3 == 2 || var3 == 3 || var3 == 4
               ? Math.pow(var1, var0 + 1)
               : (
                  var3 != 5
                     ? (
                        var3 != 6
                           ? (
                              var3 != 7
                                 ? (
                                    var3 != 8
                                       ? 1.0 - 方姮(1.0 - var1)
                                       : -Math.pow(2.0, 10.0 * var1 - 10.0) * Math.sin((10.0 * var1 - 10.75) * 2.0 * Math.PI / 3.0)
                                 )
                                 : 2.70158 * var1 * var1 * var1 - 1.70158 * var1 * var1
                           )
                           : 1.0 - Math.sqrt(Math.max(0.0, 1.0 - var1 * var1))
                     )
                     : Math.pow(2.0, 10.0 * var1 - 10.0)
               )
         )
         : 1.0 - Math.cos(var1 * Math.PI / 2.0);
   }

   public static double 方姮(double var0) {
      if (!(var0 < 0.36363636363636365)) {
         if (!(var0 < 0.7272727272727273)) {
            if (!(var0 < 0.9090909090909091)) {
               var0 -= 0.9545454545454546;
               return 7.5625 * var0 * var0 + 0.984375;
            } else {
               var0 -= 0.8181818181818182;
               return 7.5625 * var0 * var0 + 0.9375;
            }
         } else {
            var0 -= 0.5454545454545454;
            return 7.5625 * var0 * var0 + 0.75;
         }
      } else {
         return 7.5625 * var0 * var0;
      }
   }
}
