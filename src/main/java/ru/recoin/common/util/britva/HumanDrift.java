package ru.recoin.common.util.britva;

import java.util.Random;

public final class HumanDrift {
   private static final double SMOOTH = 0.8;
   private final Random rand;
   private final double sigmaYaw;
   private final double sigmaPitch;
   private final double keep;
   private double yaw;
   private double pitch;
   private double vYaw;
   private double vPitch;

   public float[] step() {
      double local1_1_mf529a966d70e109f = Math.sqrt(0.3599999999999999);
      this.vYaw = this.vYaw * 0.8 + this.rand.nextGaussian() * this.sigmaYaw * local1_1_mf529a966d70e109f;
      this.vPitch = this.vPitch * 0.8 + this.rand.nextGaussian() * this.sigmaPitch * local1_1_mf529a966d70e109f;
      double local3_2_mf529a966d70e109f = this.yaw * this.keep + this.vYaw;
      double local5_3_mf529a966d70e109f = this.pitch * this.keep + this.vPitch;
      float[] local7_4_mf529a966d70e109f = new float[]{(float)(local3_2_mf529a966d70e109f - this.yaw), (float)(local5_3_mf529a966d70e109f - this.pitch)};
      this.yaw = local3_2_mf529a966d70e109f;
      this.pitch = local5_3_mf529a966d70e109f;
      return local7_4_mf529a966d70e109f;
   }

   public float pitchOffset() {
      return (float)this.pitch;
   }

   public float yawOffset() {
      return (float)this.yaw;
   }

   public HumanDrift(long arg0_m01d09d4d2bb46699, double arg1_m01d09d4d2bb46699, double arg2_m01d09d4d2bb46699, double arg3_m01d09d4d2bb46699) {
      this.rand = new Random(arg0_m01d09d4d2bb46699);
      this.sigmaYaw = arg1_m01d09d4d2bb46699;
      this.sigmaPitch = arg2_m01d09d4d2bb46699;
      this.keep = 1.0 - 1.0 / Math.max(1.0, arg3_m01d09d4d2bb46699);
   }
}
