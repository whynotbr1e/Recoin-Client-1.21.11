package ru.recoin.common.util.britva;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Random;

public final class HumanPersona {
   private final String name;
   private final long salt;
   public final double walkOffset;
   public final int lookahead;
   public final float steerDeg;
   public final double wanderAmp;
   public final double wanderCorr;
   public final double wanderFastAmp;
   public final double wanderFastCorr;
   public final float gateMeanDeg;
   public final float gateSpreadDeg;
   public final float gateHysteresisDeg;
   public static final double REACT_PACE = Double.parseDouble(System.getProperty("human.reactPace", "0.3"));
   public final int resumeDelayMaxTicks;
   public final float turnGain;
   public final float turnTime;
   public final float pitchBaseDeg;
   public final float pitchWanderDeg;
   public final double pitchCorr;
   public final double pitchVelCorr;
   public final double pitchVelSigma;
   public final double pitchSpring;
   public final double pitchYawCouple;
   public final double hopShare;
   public final float gazeDeadFree;
   public final float gazeDeadStand;
   public final float gazeDeadPitch;
   public final float gazeBigErr;
   public final float gazeDrift;
   public final int gazeRefractMin;
   public final int gazeRefractSpan;
   public final double gazeAhead;
   public final double driftYaw;
   public final double driftPitch;
   public final double driftTau;

   public long salt() {
      return this.salt;
   }

   @Override
   public String toString() {
      return String.format(
         Locale.ROOT,
         "persona[%s: offset=%.3f lookahead=%d steer=%.0f wander=%.2f gate=%.0f±%.0f hyst=%.0f delay≤%d pitch=%.0f±%.1f turn=%.2f/%.1f gaze=%.1f/%.0f/%.1f ahead=%.1f]",
         this.name,
         this.walkOffset,
         this.lookahead,
         this.steerDeg,
         this.wanderAmp,
         this.gateMeanDeg,
         this.gateSpreadDeg,
         this.gateHysteresisDeg,
         this.resumeDelayMaxTicks,
         this.pitchBaseDeg,
         this.pitchWanderDeg,
         this.turnGain,
         this.turnTime,
         this.gazeDeadFree,
         this.gazeDeadStand,
         this.gazeDeadPitch,
         this.gazeAhead
      );
   }

   private HumanPersona(String arg0_m6354d77f90f9d3fb) {
      this.name = arg0_m6354d77f90f9d3fb;
      this.salt = hash64(arg0_m6354d77f90f9d3fb + "/salt");
      Random local2_1_m6354d77f90f9d3fb = new Random(hash64(arg0_m6354d77f90f9d3fb));
      this.walkOffset = 0.1 + 0.1 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.lookahead = 4 + local2_1_m6354d77f90f9d3fb.nextInt(4);
      this.wanderAmp = 0.2 + 0.1 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.wanderCorr = 0.975 + 0.015 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.wanderFastAmp = 0.05 + 0.03 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.wanderFastCorr = 0.88 + 0.06 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.steerDeg = (float)(22.0 + 8.0 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.gateMeanDeg = (float)(22.0 + 10.0 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.gateSpreadDeg = (float)(6.0 + 4.0 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.gateHysteresisDeg = (float)(5.0 + 6.0 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.resumeDelayMaxTicks = (int)Math.max(1L, Math.round((3 + local2_1_m6354d77f90f9d3fb.nextInt(7)) * REACT_PACE));
      this.turnGain = (float)(0.45 + 0.2 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.turnTime = (float)(1.2 + 0.6 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.pitchBaseDeg = (float)(2.0 + 10.0 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.pitchWanderDeg = (float)(2.4 + 1.2 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.pitchCorr = 0.96 + 0.025 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.pitchVelCorr = 0.68 + 0.08 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.pitchVelSigma = 1.0 + 0.4 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.pitchSpring = 0.02 + 0.01 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.pitchYawCouple = 0.04 + 0.04 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.hopShare = 0.35 + 0.5 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.gazeDeadFree = (float)(5.0 + 3.0 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.gazeDeadStand = (float)(16.0 + 8.0 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.gazeDeadPitch = (float)(3.0 + 2.0 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.gazeBigErr = (float)(30.0 + 10.0 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.gazeRefractMin = 3 + local2_1_m6354d77f90f9d3fb.nextInt(3);
      this.gazeRefractSpan = 4 + local2_1_m6354d77f90f9d3fb.nextInt(3);
      this.gazeDrift = (float)(0.08 + 0.12 * local2_1_m6354d77f90f9d3fb.nextDouble());
      this.gazeAhead = 4.0 + 1.5 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.driftYaw = 1.1 + 0.6 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.driftPitch = 1.0 + 0.5 * local2_1_m6354d77f90f9d3fb.nextDouble();
      this.driftTau = 10.0 + 5.0 * local2_1_m6354d77f90f9d3fb.nextDouble();
   }

   public static HumanPersona of(String arg0_mf1c6150cf6e00171) {
      return new HumanPersona(arg0_mf1c6150cf6e00171 != null && !arg0_mf1c6150cf6e00171.isEmpty() ? arg0_mf1c6150cf6e00171 : "");
   }

   public String name() {
      return this.name;
   }




   public static long hash64(String arg0_m1bc7afa828960e2b) {
      long local1_1_m1bc7afa828960e2b = -3750763034362895579L;

      for (byte local6_3_m1bc7afa828960e2b : arg0_m1bc7afa828960e2b.getBytes(StandardCharsets.UTF_8)) {
         local1_1_m1bc7afa828960e2b ^= local6_3_m1bc7afa828960e2b & 0xFF;
         local1_1_m1bc7afa828960e2b *= 1099511628211L;
      }

      return local1_1_m1bc7afa828960e2b;
   }
}
