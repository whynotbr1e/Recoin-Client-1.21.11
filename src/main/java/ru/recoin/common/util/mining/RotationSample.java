package ru.recoin.common.util.mining;

public final class RotationSample {
   public static final int UNKNOWN_TICK = -1;
   public final int tick;
   public final float yawError;
   public final float pitchError;
   public final float distance;
   public final float targetSpeed;
   public final float targetYawSpeed;
   public final float targetPitchSpeed;
   public final boolean critical;
   public final float fallDistance;
   public final float targetHealth;
   public final float attackCooldown;
   public final float yawStep;
   public final float pitchStep;

   public RotationSample(
      int tick,
      float yawError,
      float pitchError,
      float distance,
      float targetSpeed,
      float targetYawSpeed,
      float targetPitchSpeed,
      boolean critical,
      float fallDistance,
      float targetHealth,
      float attackCooldown,
      float yawStep,
      float pitchStep
   ) {
      this.tick = tick;
      this.yawError = yawError;
      this.pitchError = pitchError;
      this.distance = distance;
      this.targetSpeed = targetSpeed;
      this.targetYawSpeed = targetYawSpeed;
      this.targetPitchSpeed = targetPitchSpeed;
      this.critical = critical;
      this.fallDistance = fallDistance;
      this.targetHealth = targetHealth;
      this.attackCooldown = attackCooldown;
      this.yawStep = yawStep;
      this.pitchStep = pitchStep;
   }

   public RotationSample(
      float yawError,
      float pitchError,
      float distance,
      float targetSpeed,
      boolean critical,
      float fallDistance,
      float targetHealth,
      float attackCooldown,
      float yawStep,
      float pitchStep
   ) {
      this(
         -1,
         yawError,
         pitchError,
         distance,
         targetSpeed,
         0.0F,
         0.0F,
         critical,
         fallDistance,
         targetHealth,
         attackCooldown,
         yawStep,
         pitchStep
      );
   }

   public boolean isNextTickAfter(RotationSample previousSample) {
      return previousSample != null && this.tick != -1 && previousSample.tick != -1 && this.tick == previousSample.tick + 1;
   }
}
