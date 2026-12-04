package ru.recoin.common.util.britva;

import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

public final class NeuralRotationSmoother {
   public static final float к衣 = 20.0F;
   public static final float кЪ = 25.0F;
   private static final float кЧ = 2.0F;
   private static final float кп = 3.0F;
   private static final boolean booleanValue2 = true;
   private static final float кР = 42.0F;
   private static final float кМ = 32.0F;
   private static final float кб = 0.35F;
   private static final float кГ = 0.75F;
   private final Random random = new Random();
   private final TrailingZeroGaussianNoise smoothTimeNoise = new TrailingZeroGaussianNoise(6, new Random().nextLong());
   private float yawVelocity;
   private float pitchVelocity;
   private float yaw;
   private float pitch;
   private boolean initialized;
   private double yawQuantizationRemainder;
   private double pitchQuantizationRemainder;
   private float previousYawStep;
   private float previousPitchStep;
   private float yawResidual;
   private float pitchResidual;
   private int overshootTicksRemaining;
   private float overshootDirection;
   private float overshootDegrees;
   private float pitchSpeedScale = 1.0F;
   private float pitchSmoothTimeScale = 1.0F;
   private float yawSpeedScale = 1.0F;
   private static final float MIN_PITCH_SPEED_SCALE = 0.01F;
   private static final float MIN_PITCH_SMOOTH_TIME_SCALE = 0.01F;
   private static final float MIN_YAW_SPEED_SCALE = 0.01F;
   private static final float DEFAULT_SETTLED_TOLERANCE = 0.75F;
   private static final float TARGET_MIN_PITCH = -90.0F;
   private static final float TARGET_MAX_PITCH = 90.0F;
   private static final float MODEL_MIN_YAW_SPEED = 0.35F;
   private static final float MODEL_MAX_YAW_SPEED = 42.0F;
   private static final float MODEL_MIN_PITCH_SPEED = 0.35F;
   private static final float MODEL_MAX_PITCH_SPEED = 32.0F;
   private static final float FALLBACK_YAW_SPEED_BASE = 0.6F;
   private static final float FALLBACK_YAW_ERROR_GAIN = 0.12F;
   private static final float FALLBACK_MIN_YAW_SPEED = 0.35F;
   private static final float FALLBACK_MAX_YAW_SPEED = 42.0F;
   private static final float FALLBACK_PITCH_SPEED_BASE = 0.5F;
   private static final float FALLBACK_PITCH_ERROR_GAIN = 0.1F;
   private static final float FALLBACK_MIN_PITCH_SPEED = 0.35F;
   private static final float FALLBACK_MAX_PITCH_SPEED = 32.0F;
   private static final float MIN_LOOK_SPEED = 0.05F;
   private static final float SCALED_MIN_YAW_SPEED = 0.35F;
   private static final float SCALED_MAX_YAW_SPEED = 42.0F;
   private static final float FINAL_MIN_YAW_SPEED = 0.35F;
   private static final float SCALED_MIN_PITCH_SPEED = 0.35F;
   private static final float SCALED_MAX_PITCH_SPEED = 32.0F;
   private static final float FINAL_MIN_PITCH_SPEED = 0.35F;
   private static final float ERROR_SMOOTHING_SCALE = 6.0F;
   private static final float MIN_SMOOTH_TIME = 0.5F;
   private static final float BASE_SMOOTH_TIME = 3.0F;
   private static final float SMOOTH_TIME_BASE_FACTOR = 0.8F;
   private static final float SMOOTH_TIME_ERROR_FACTOR = 0.6F;
   private static final float SMOOTH_TIME_NOISE_GAIN = 0.095F;
   private static final float MIN_NOISE_SMOOTH_FACTOR = 0.6F;
   private static final float MAX_NOISE_SMOOTH_FACTOR = 1.5F;
   private static final float OVERSHOOT_ERROR_THRESHOLD = 12.0F;
   private static final float OVERSHOOT_CHANCE = 0.05F;
   private static final float OVERSHOOT_BASE_DEGREES = 3.0F;
   private static final float OVERSHOOT_RANDOM_DEGREES = 5.0F;
   private static final float SMOOTH_MIN_PITCH = -90.0F;
   private static final float SMOOTH_MAX_PITCH = 90.0F;
   private static final float QUANTIZED_MIN_PITCH = -90.0F;
   private static final float QUANTIZED_MAX_PITCH = 90.0F;
   private static final float MIN_SMOOTH_DAMP_TIME = 1.0E-4F;
   private static final float DAMP_EXP_QUADRATIC = 0.48F;
   private static final float DAMP_EXP_CUBIC = 0.235F;
   private static final double SENSITIVITY_SCALE = 0.6;
   private static final double SENSITIVITY_OFFSET = 0.2;
   private static final float MOUSE_STEP_CUBIC_SCALE = 8.0F;
   private static final float MOUSE_STEP_DEGREES_SCALE = 0.15F;
   private static final double YAW_REMAINDER_ZERO_THRESHOLD = 0.001;
   private static final float MIN_YAW_REMAINDER = -0.5F;
   private static final float MAX_YAW_REMAINDER = 0.5F;
   private static final double PITCH_REMAINDER_ZERO_THRESHOLD = 0.001;
   private static final float MIN_PITCH_REMAINDER = -0.5F;
   private static final float MAX_PITCH_REMAINDER = 0.5F;

   public void invalidate() {
      this.initialized = false;
      this.yawVelocity = 0.0F;
      this.pitchVelocity = 0.0F;
   }

   public boolean isYawSettled(float tolerance) {
      return !this.initialized || Math.abs(this.yawResidual) <= tolerance;
   }

   public float getYawResidual() {
      return this.initialized ? this.yawResidual : 0.0F;
   }

   private static float mouseStepDegrees() {
      MinecraftClient minecraft = MinecraftClient.getInstance();
      if (minecraft != null && minecraft.options != null) {
         double sensitivity = minecraft.options.getMouseSensitivity().getValue();
         float scaledSensitivity = (float)(sensitivity * SENSITIVITY_SCALE + SENSITIVITY_OFFSET);
         return scaledSensitivity * scaledSensitivity * scaledSensitivity * MOUSE_STEP_CUBIC_SCALE * MOUSE_STEP_DEGREES_SCALE;
      } else {
         return 0.0F;
      }
   }

   public void reset() {
      this.invalidate();
      this.yawQuantizationRemainder = 0.0;
      this.pitchQuantizationRemainder = 0.0;
      this.previousYawStep = 0.0F;
      this.previousPitchStep = 0.0F;
      this.yawResidual = 0.0F;
      this.pitchResidual = 0.0F;
      this.overshootTicksRemaining = 0;
      this.smoothTimeNoise.reset();
   }

   private float quantizePitch(float current, float target) {
      float mouseStep = mouseStepDegrees();
      if (mouseStep <= 0.0F) {
         return target;
      }

      double units = (target - current) / mouseStep + this.pitchQuantizationRemainder;
      long roundedUnits = Math.round(units);
      double remainder = units - roundedUnits;
      if (Math.abs(remainder) < PITCH_REMAINDER_ZERO_THRESHOLD) {
         remainder = 0.0;
      }

      this.pitchQuantizationRemainder = MathHelper.clamp((float)remainder, MIN_PITCH_REMAINDER, MAX_PITCH_REMAINDER);
      return current + (float)roundedUnits * mouseStep;
   }

   public void setPitchScales(float speedScale, float smoothTimeScale) {
      this.pitchSpeedScale = Math.max(MIN_PITCH_SPEED_SCALE, speedScale);
      this.pitchSmoothTimeScale = Math.max(MIN_PITCH_SMOOTH_TIME_SCALE, smoothTimeScale);
   }

   private float smoothDampAxis(
      float current, float target, boolean yawAxis, float maxSpeed, float smoothTime
   ) {
      smoothTime = Math.max(MIN_SMOOTH_DAMP_TIME, smoothTime);
      float deltaTime = 1.0F;
      float omega = 2.0F / smoothTime;
      float decayArgument = omega * deltaTime;
      float decay = 1.0F
         / (
            1.0F
               + decayArgument
               + DAMP_EXP_QUADRATIC * decayArgument * decayArgument
               + DAMP_EXP_CUBIC * decayArgument * decayArgument * decayArgument
         );
      float change = current - target;
      float originalTarget = target;
      float maxChange = maxSpeed * smoothTime;
      change = MathHelper.clamp(change, -maxChange, maxChange);
      target = current - change;
      float velocity = yawAxis ? this.yawVelocity : this.pitchVelocity;
      float temporary = (velocity + omega * change)
         * deltaTime;
      velocity = (velocity - omega * temporary) * decay;
      float output = target + (change + temporary) * decay;
      if (originalTarget - current > 0.0F == output > originalTarget) {
         output = originalTarget;
         velocity = (output - originalTarget) / deltaTime;
      }

      if (yawAxis) {
         this.yawVelocity = velocity;
      } else {
         this.pitchVelocity = velocity;
      }

      return output;
   }

   public float getYaw() {
      return this.yaw;
   }

   public void setYawSpeedScale(float scale) {
      this.yawSpeedScale = Math.max(MIN_YAW_SPEED_SCALE, scale);
   }

   public void update(
      float targetYaw,
      float targetPitch,
      float currentYaw,
      float currentPitch,
      float targetDistance,
      float horizontalSpeed,
      float lookSpeed
   ) {
      if (!this.initialized) {
         this.yaw = currentYaw;
         this.pitch = currentPitch;
         this.initialized = true;
         this.yawVelocity = 0.0F;
         this.pitchVelocity = 0.0F;
      }

      float previousYaw = this.yaw;
      float previousPitch = this.pitch;
      float desiredYaw = targetYaw;
      float desiredPitch = MathHelper.clamp(targetPitch, TARGET_MIN_PITCH, TARGET_MAX_PITCH);
      float yawError = MathHelper.wrapDegrees(desiredYaw - previousYaw);
      float pitchError = desiredPitch - previousPitch;
      RotationNeuralNetwork model = NeuroModelLoader.getModel();
      float yawSpeed;
      float pitchSpeed;
      if (model != null) {
         double[] prediction = model.predict(
            new double[]{
               Math.abs(yawError),
               Math.abs(pitchError),
               targetDistance,
               horizontalSpeed,
               0.0,
               this.previousYawStep,
               this.previousPitchStep
            }
         );
         yawSpeed = MathHelper.clamp((float)prediction[0], MODEL_MIN_YAW_SPEED, MODEL_MAX_YAW_SPEED);
         pitchSpeed = MathHelper.clamp((float)prediction[1], MODEL_MIN_PITCH_SPEED, MODEL_MAX_PITCH_SPEED);
      } else {
         yawSpeed = MathHelper.clamp(FALLBACK_YAW_SPEED_BASE + FALLBACK_YAW_ERROR_GAIN * Math.abs(yawError), FALLBACK_MIN_YAW_SPEED, FALLBACK_MAX_YAW_SPEED);
         pitchSpeed = MathHelper.clamp(FALLBACK_PITCH_SPEED_BASE + FALLBACK_PITCH_ERROR_GAIN * Math.abs(pitchError), FALLBACK_MIN_PITCH_SPEED, FALLBACK_MAX_PITCH_SPEED);
      }

      float speedFactor = Math.max(MIN_LOOK_SPEED, lookSpeed - this.random.nextFloat() * 2.0F);
      yawSpeed = MathHelper.clamp(yawSpeed * speedFactor, SCALED_MIN_YAW_SPEED, SCALED_MAX_YAW_SPEED) * this.yawSpeedScale;
      yawSpeed = Math.max(FINAL_MIN_YAW_SPEED, yawSpeed);
      pitchSpeed = MathHelper.clamp(pitchSpeed * speedFactor, SCALED_MIN_PITCH_SPEED, SCALED_MAX_PITCH_SPEED) * this.pitchSpeedScale;
      pitchSpeed = Math.max(FINAL_MIN_PITCH_SPEED, pitchSpeed);
      float angularError = (float)Math.sqrt(
         yawError * yawError + pitchError * pitchError
      );
      float errorFactor = 1.0F / (1.0F + angularError / ERROR_SMOOTHING_SCALE);
      float smoothTime = Math.max(MIN_SMOOTH_TIME, BASE_SMOOTH_TIME * (SMOOTH_TIME_BASE_FACTOR + SMOOTH_TIME_ERROR_FACTOR * errorFactor) / speedFactor);
      smoothTime *= MathHelper.clamp(1.0F + (float)this.smoothTimeNoise.nextSample() * SMOOTH_TIME_NOISE_GAIN, MIN_NOISE_SMOOTH_FACTOR, MAX_NOISE_SMOOTH_FACTOR);
      float overshoot = 0.0F;
      if (this.overshootTicksRemaining > 0) {
         overshoot = this.overshootDirection * this.overshootDegrees;
         this.overshootTicksRemaining--;
      } else if (Math.abs(yawError) > OVERSHOOT_ERROR_THRESHOLD && this.random.nextFloat() < OVERSHOOT_CHANCE) {
         this.overshootTicksRemaining = 1 + this.random.nextInt(2);
         this.overshootDirection = Math.signum(yawError);
         this.overshootDegrees = OVERSHOOT_BASE_DEGREES + this.random.nextFloat() * OVERSHOOT_RANDOM_DEGREES;
         overshoot = this.overshootDirection * this.overshootDegrees;
      }

      float smoothedYaw = this.smoothYaw(
         previousYaw, desiredYaw + overshoot, yawSpeed, smoothTime
      );
      float smoothedPitch = MathHelper.clamp(
         this.smoothPitch(previousPitch, desiredPitch, pitchSpeed / this.pitchSmoothTimeScale, smoothTime * this.pitchSmoothTimeScale),
         SMOOTH_MIN_PITCH,
         SMOOTH_MAX_PITCH
      );
      float quantizedYaw = this.quantizeYaw(previousYaw, smoothedYaw);
      float quantizedPitch = MathHelper.clamp(this.quantizePitch(previousPitch, smoothedPitch), QUANTIZED_MIN_PITCH, QUANTIZED_MAX_PITCH);
      this.previousYawStep = Math.abs(MathHelper.wrapDegrees(quantizedYaw - previousYaw));
      this.previousPitchStep = Math.abs(quantizedPitch - previousPitch);
      this.yaw = quantizedYaw;
      this.pitch = quantizedPitch;
      this.yawResidual = MathHelper.wrapDegrees(desiredYaw - quantizedYaw);
      this.pitchResidual = desiredPitch - quantizedPitch;
   }

   private float smoothPitch(float current, float target, float maxSpeed, float smoothTime) {
      return this.smoothDampAxis(current, target, false, maxSpeed, smoothTime);
   }

   public float getPitch() {
      return this.pitch;
   }

   public boolean isSettled() {
      return this.isSettledWithin(DEFAULT_SETTLED_TOLERANCE);
   }

   private float smoothYaw(float current, float target, float maxSpeed, float smoothTime) {
      target = current + MathHelper.wrapDegrees(target - current);
      return this.smoothDampAxis(current, target, true, maxSpeed, smoothTime);
   }

   private float quantizeYaw(float current, float target) {
      float mouseStep = mouseStepDegrees();
      if (mouseStep <= 0.0F) {
         return target;
      }

      double units = MathHelper.wrapDegrees(target - current) / mouseStep + this.yawQuantizationRemainder;
      long roundedUnits = Math.round(units);
      double remainder = units - roundedUnits;
      if (Math.abs(remainder) < YAW_REMAINDER_ZERO_THRESHOLD) {
         remainder = 0.0;
      }

      this.yawQuantizationRemainder = MathHelper.clamp((float)remainder, MIN_YAW_REMAINDER, MAX_YAW_REMAINDER);
      return current + (float)roundedUnits * mouseStep;
   }

   public boolean isSettledWithin(float tolerance) {
      return !this.initialized || Math.abs(this.yawResidual) <= tolerance && Math.abs(this.pitchResidual) <= tolerance;
   }
}
