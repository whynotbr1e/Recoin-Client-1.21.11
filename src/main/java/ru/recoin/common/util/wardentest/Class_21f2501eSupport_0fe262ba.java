package ru.recoin.common.util.wardentest;

public final class Class_21f2501eSupport_0fe262ba {
   public int 字帘;
   public double 字帙;
   public double 字帚;
   public double 字帛;
   public double[] 字帜;
   public double[] 字帝;
   public double[] 字帞;
   public double 字帟;
   public double 字帠;
   public double 字帡;
   public double 字帢;
   public double 字帣;
   public double 字帤;
   public double 字帥;
   public double 字带;
   public double 字帧;

   public Class_21f2501eSupport_0fe262ba(double var1, double var3, double var5, double[] var7, double[] var8) {
      this.字帘 = var7.length;
      this.字帙 = var1;
      this.字帚 = var3;
      this.字帛 = var5;
      this.字帜 = Class_21f2501e.方婆(var7, true);
      this.字帝 = Class_21f2501e.方婆(var8, true);
      this.字帞 = Class_21f2501e.方婆(var8, false);
      this.字帟 = this.字帜[var7.length];
      this.字帠 = this.字帝[var8.length];
      this.字帡 = this.字帞[var8.length];
      this.字帢 = Class_21f2501e.方婅(var7, 0);
      this.字帣 = Class_21f2501e.方婅(var8, 0);
      this.字帤 = Class_21f2501e.方婅(var7, 1);
      this.字帥 = Class_21f2501e.方婅(var8, 1);
      this.字带 = Class_21f2501e.方婅(var7, 2);
      this.字帧 = Class_21f2501e.方婅(var8, 2);
   }

   public int ticks() {
      return this.字帘;
   }

   public double angle() {
      return this.字帟;
   }

   public double pitchMagnitude() {
      return this.字帠;
   }

   public double peakYaw() {
      return this.字帢;
   }

   public double peakPitch() {
      return this.字帣;
   }

   public double accelerationYaw() {
      return this.字帤;
   }

   public double accelerationPitch() {
      return this.字帥;
   }

   public double jerkYaw() {
      return this.字带;
   }

   public double jerkPitch() {
      return this.字帧;
   }

   public double yawProgress(double var1) {
      return Class_21f2501e.方婄(this.字帜, var1) / this.字帟;
   }

   public double pitchProgress(double var1) {
      return !(this.字帠 < 0.01) ? Class_21f2501e.方婄(this.字帝, var1) / this.字帠 : this.yawProgress(var1);
   }

   public double pitchArc(double var1) {
      return (Class_21f2501e.方婄(this.字帞, var1) - this.字帡 * this.yawProgress(var1)) / this.字帟;
   }
}
