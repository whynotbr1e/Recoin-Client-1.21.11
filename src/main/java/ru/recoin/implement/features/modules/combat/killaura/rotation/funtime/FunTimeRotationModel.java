package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;

import java.util.Random;

public final class FunTimeRotationModel {
    private static final double[] IMPULSE_SHAPE = new double[]{0.45, 1.0, 0.35};
    private static final double AIM_RATE = 1.68;
    private final Random random;
    private final Random noiseRandom;
    private final FunTimeEasing[] easings = FunTimeEasing.values();
    private int easingIndex = this.easings.length;
    private FunTimeEasing yawEasing = FunTimeEasing.IN_OUT_SINE;
    private FunTimeEasing pitchEasing = FunTimeEasing.OUT_SINE;
    private int lastRotationTick = Integer.MIN_VALUE;
    private int segmentStartTick;
    private int segmentTicks;
    private int pointStartTick;
    private int pointTicks;
    private Rotation lastRotation;
    private double startYaw;
    private double startPitch;
    private double endYaw;
    private double endPitch;
    private double yawCarry;
    private double pitchCarry;
    private double yawVelocity;
    private double pitchVelocity;
    private double yawRemainder;
    private double pitchRemainder;
    private double previousTargetYaw;
    private double previousTargetPitch;
    private double targetYawVelocity;
    private double targetPitchVelocity;
    private double yawNoise;
    private double pitchNoise;
    private double impulse;
    private int impulseTicks;
    private double phase;
    private double speedMultiplier = 1.0;
    private double overshoot;
    private double speedNoise;
    private double yawAcceleration;
    private double pitchAcceleration;
    private GazePhase gazePhase = GazePhase.AIM;
    private boolean gazeInitialized;
    private boolean newGaze;
    private int lastGazeTick = Integer.MIN_VALUE;
    private int nextReleaseTick;
    private double releaseYaw;
    private double releasePitch;
    private Rotation lastGaze;
    private FunTimeProfile profile;
    private int profileIndex = -1;
    private Point point = new Point(0.5, 0.58, 0.5);
    private Point pointTarget = this.point;
    private int lastPointTick = Integer.MIN_VALUE;
    private double pointVelocityX;
    private double pointVelocityY;
    private double pointVelocityZ;
    private double pointPhase;

    public FunTimeRotationModel(Random randomSource) {
        this.random = randomSource;
        this.noiseRandom = new Random(randomSource.nextLong());
    }

    public void reset() {
        this.lastRotationTick = Integer.MIN_VALUE;
        this.lastRotation = null;
        this.segmentTicks = this.pointTicks = 0;
        this.yawVelocity = this.pitchVelocity = this.yawRemainder = this.pitchRemainder = 0.0;
        this.previousTargetYaw = this.previousTargetPitch = this.targetYawVelocity = this.targetPitchVelocity = 0.0;
        this.yawCarry = this.pitchCarry = 0.0;
        this.yawNoise = this.pitchNoise = this.impulse = 0.0;
        this.impulseTicks = 0;
        this.speedNoise = this.yawAcceleration = this.pitchAcceleration = 0.0;
        this.gazePhase = GazePhase.AIM;
        this.gazeInitialized = false;
        this.lastGazeTick = Integer.MIN_VALUE;
        this.lastGaze = null;
        this.newGaze = true;
        this.profile = null;
        this.profileIndex = -1;
        this.phase = this.random.nextDouble() * Math.PI * 2.0;
        this.point = this.pointTarget = new Point(0.5, 0.58, 0.5);
        this.lastPointTick = Integer.MIN_VALUE;
        this.pointVelocityX = this.pointVelocityY = this.pointVelocityZ = 0.0;
        this.pointPhase = this.phase;
    }

    public Rotation gaze(int tick, float currentYaw, float currentPitch, float targetYaw, float targetPitch, float yawRadius, float pitchRadius, boolean aiming) {
        if (tick == this.lastGazeTick && this.lastGaze != null) {
            return this.lastGaze;
        }

        if (tick < this.lastGazeTick) {
            this.reset();
        }

        GazePhase phase = !aiming ? GazePhase.RELEASE : GazePhase.AIM;
        if (!this.gazeInitialized || this.gazePhase != phase) {
            this.segmentTicks = 0;
            this.targetYawVelocity = this.targetPitchVelocity = 0.0;
            this.newGaze = true;
            this.gazeInitialized = true;
            this.nextReleaseTick = tick;
        }

        this.gazePhase = phase;
        this.lastGazeTick = tick;
        if (phase == GazePhase.AIM) {
            return this.lastGaze = new Rotation(targetYaw, targetPitch);
        }

        boolean releaseHitsTarget = Math.abs(wrap(this.releaseYaw - targetYaw)) < yawRadius + 5.0F && Math.abs(this.releasePitch - targetPitch) < pitchRadius + 4.0F;
        if (tick >= this.nextReleaseTick || releaseHitsTarget) {
            double side = !(Math.abs(wrap(currentYaw - targetYaw)) > yawRadius + 4.0F) ? (!this.random.nextBoolean() ? -1 : 1) : Math.signum(wrap(currentYaw - targetYaw));
            this.releaseYaw = targetYaw + side * (Math.min(75.0F, yawRadius) + 7.0F + this.random.nextDouble() * 12.0);
            this.releasePitch = clamp(currentPitch * 0.5 + (this.random.nextDouble() - 0.5) * 20.0, -65.0, 65.0);
            this.nextReleaseTick = tick + 13 + this.random.nextInt(24);
        }

        return this.lastGaze = new Rotation(
            (float)(this.releaseYaw + Math.sin(tick * 0.083 + this.phase) * 2.3), (float)clamp(this.releasePitch + Math.sin(tick * 0.067 + this.phase) * 1.4, -85.0, 85.0)
        );
    }

    public Point aimPoint(int tick, Motion motion) {
        if (this.lastPointTick == tick) {
            return this.point;
        }

        if (this.pointTicks == 0 || tick < this.pointStartTick || tick - this.pointStartTick >= this.pointTicks) {
            this.choosePoint(tick, false);
        }

        this.pointPhase = this.pointPhase + (0.19 + clamp((motion.speed + motion.targetSpeed) * 0.13, 0.0, 0.11));
        double desiredX = clamp(0.5 + (this.pointTarget.x - 0.5) * 0.55 + Math.sin(this.pointPhase) * 0.3 + Math.sin(this.pointPhase * 0.43 + this.phase) * 0.08, 0.08, 0.92);
        double desiredY = clamp(
            0.53
                + (this.pointTarget.y - 0.53) * 0.55
                + Math.sin(this.pointPhase * 0.73 + this.phase) * 0.29
                + Math.cos(this.pointPhase * 0.31) * 0.07
                + clamp(motion.verticalSpeed * 0.04, -0.04, 0.04),
            0.16,
            0.9
        );
        double desiredZ = clamp(0.5 + (this.pointTarget.z - 0.5) * 0.55 + Math.cos(this.pointPhase * 0.91 + this.phase) * 0.3 + Math.sin(this.pointPhase * 0.37) * 0.08, 0.08, 0.92);
        this.pointVelocityX = this.pointVelocityX + clamp((desiredX - this.point.x) * 0.22 - this.pointVelocityX * 0.4, -0.028, 0.028);
        this.pointVelocityY = this.pointVelocityY + clamp((desiredY - this.point.y) * 0.22 - this.pointVelocityY * 0.4, -0.028, 0.028);
        this.pointVelocityZ = this.pointVelocityZ + clamp((desiredZ - this.point.z) * 0.22 - this.pointVelocityZ * 0.4, -0.028, 0.028);
        double velocityScale = Math.min(1.0, 0.112 / Math.max(1.0E-4, Math.sqrt(this.pointVelocityX * this.pointVelocityX + this.pointVelocityY * this.pointVelocityY + this.pointVelocityZ * this.pointVelocityZ)));
        this.pointVelocityX *= velocityScale;
        this.pointVelocityY *= velocityScale;
        this.pointVelocityZ *= velocityScale;
        double x = clamp(this.point.x + this.pointVelocityX, 0.08, 0.92);
        double y = clamp(this.point.y + this.pointVelocityY, 0.16, 0.9);
        double z = clamp(this.point.z + this.pointVelocityZ, 0.08, 0.92);
        if (x == 0.08 || x == 0.92) {
            this.pointVelocityX *= -0.25;
        }

        if (y == 0.16 || y == 0.9) {
            this.pointVelocityY *= -0.25;
        }

        if (z == 0.08 || z == 0.92) {
            this.pointVelocityZ *= -0.25;
        }

        this.point = new Point(x, y, z);
        this.lastPointTick = tick;
        return this.point;
    }

    public void onAttack(int tick) {
        this.choosePoint(tick, true);
    }

    public void choosePoint(int tick, boolean attacked) {
        int attempts = 0;

        Point nextPoint;
        do {
            nextPoint = new Point(0.12 + this.random.nextDouble() * 0.76, 0.2 + this.random.nextDouble() * 0.66, 0.12 + this.random.nextDouble() * 0.76);
        } while (pointDistance(this.point, nextPoint) < 0.25 && ++attempts < 12);

        if (pointDistance(this.point, nextPoint) < 0.25) {
            nextPoint = new Point(!(this.point.x < 0.5) ? 0.14 : 0.86, !(this.point.y < 0.53) ? 0.24 : 0.82, !(this.point.z < 0.5) ? 0.14 : 0.86);
        }

        if (attacked && Math.abs(nextPoint.y - this.point.y) < 0.18) {
            nextPoint = new Point(nextPoint.x, !(this.point.y < 0.53) ? 0.24 : 0.82, nextPoint.z);
        }

        this.pointTarget = nextPoint;
        this.pointStartTick = tick;
        int duration = !attacked ? 9 + this.random.nextInt(13) : 6 + this.random.nextInt(6);
        this.pointTicks = Math.max(duration, (int)Math.ceil(pointDistance(this.point, nextPoint) * Math.PI / 0.22));
    }

    public Rotation rotate(int tick, float currentYaw, float currentPitch, float targetYaw, float targetPitch, float sensitivityStep, Motion motion) {
        if (tick == this.lastRotationTick && this.lastRotation != null) {
            return this.lastRotation;
        }

        if (tick < this.lastRotationTick) {
            this.reset();
        }

        double step = Math.max(1.0E-4, sensitivityStep);
        double yawDelta = wrap(targetYaw - currentYaw);
        double pitchDelta = clamp(targetPitch, -90.0, 90.0) - currentPitch;
        boolean aiming = this.gazePhase == GazePhase.AIM;
        boolean firstAim = this.newGaze && aiming;
        double rate = !aiming ? 1.0 : AIM_RATE;
        if (!this.newGaze && this.lastRotation != null && tick - this.lastRotationTick == 1) {
            double yawMovement = wrap(targetYaw - this.previousTargetYaw);
            double pitchMovement = targetPitch - this.previousTargetPitch;
            this.targetYawVelocity = !(Math.abs(yawMovement) < 35.0) ? 0.0 : lerp(this.targetYawVelocity, yawMovement, 0.65);
            this.targetPitchVelocity = !(Math.abs(pitchMovement) < 20.0) ? 0.0 : lerp(this.targetPitchVelocity, pitchMovement, 0.65);
        } else {
            this.targetYawVelocity = this.targetPitchVelocity = 0.0;
        }

        this.previousTargetYaw = targetYaw;
        this.previousTargetPitch = targetPitch;
        this.newGaze = false;
        if (this.segmentTicks == 0 || (tick - this.segmentStartTick) * rate >= this.segmentTicks || Math.abs(wrap(targetYaw - this.endYaw)) > 85.0 || Math.abs(targetPitch - this.endPitch) > 40.0) {
            this.startYaw = currentYaw;
            this.startPitch = currentPitch;
            this.endYaw = targetYaw;
            this.endPitch = targetPitch;
            this.yawCarry = carryVelocity(yawDelta, this.targetYawVelocity);
            this.pitchCarry = carryVelocity(pitchDelta, this.targetPitchVelocity);
            this.segmentStartTick = tick;
            this.profileIndex = FunTimeProfiles.select(this.random, Math.hypot(yawDelta, pitchDelta), motion.distance, motion.speed, motion.targetSpeed, this.profileIndex);
            this.profile = FunTimeProfiles.get(this.profileIndex);
            this.segmentTicks = this.profile.ticks();
            this.yawEasing = this.nextEasing();
            this.pitchEasing = this.nextEasing();
            this.speedMultiplier = 0.88 + this.random.nextDouble() * 0.24;
            this.overshoot = Math.abs(yawDelta) > 8.0 && this.random.nextDouble() < 0.13 ? Math.copySign(0.25 + this.random.nextDouble() * 0.65, yawDelta) : 0.0;
        }

        double segmentAge = (tick - this.segmentStartTick + 1) * rate;
        double progress = clamp(segmentAge / this.segmentTicks, 0.0, 1.0);
        double yawProgress = 0.94 * this.profile.yawProgress(segmentAge) + 0.06 * this.yawEasing.apply(progress);
        double pitchProgress = 0.94 * this.profile.pitchProgress(segmentAge) + 0.06 * this.pitchEasing.apply(progress);
        double curveYaw = this.startYaw + (wrap(this.endYaw - this.startYaw) - this.yawCarry) * yawProgress + this.yawCarry + wrap(targetYaw - this.endYaw) + this.overshoot * Math.sin(progress * Math.PI);
        double yawSpan = wrap(this.endYaw - this.startYaw);
        double pitchSpan = this.endPitch - this.startPitch;
        double pitchArc = clamp(this.profile.pitchArc(segmentAge) * Math.abs(yawSpan) * 0.22, -2.0, 2.0);
        double curvePitch = this.startPitch + (this.endPitch - this.startPitch - this.pitchCarry) * pitchProgress + this.pitchCarry + targetPitch - this.endPitch + pitchArc;
        double distanceScale = distanceFactor(motion.distance);
        double movementScale = 1.0
            + clamp(motion.speed * 0.5, 0.0, 0.24)
            + clamp(motion.fallDistance * 0.012, 0.0, 0.1)
            + Math.sin(clamp(motion.swing, 0.0, 1.0) * Math.PI) * 0.07
            + clamp(motion.targetSpeed * 0.45, 0.0, 0.2)
            + clamp(Math.abs(motion.verticalSpeed) * 0.12, 0.0, 0.1)
            + clamp(Math.abs(motion.closingSpeed) * 0.3, 0.0, 0.12);
        this.speedNoise = clamp(this.speedNoise * 0.94 + this.random.nextGaussian() * 0.014, -0.12, 0.12);
        double trackingScale = clamp(Math.abs(this.targetYawVelocity) / 85.0, 0.0, 0.16);
        double phaseScale = !aiming ? 0.72 : 1.36;
        double yawScale = Math.max(0.04, Math.hypot(yawSpan, pitchSpan) / this.profile.angle());
        double pitchScale = Math.max(yawScale, Math.abs(pitchSpan) / Math.max(1.0, this.profile.pitchMagnitude()));
        double speedScale = distanceScale * movementScale * this.speedMultiplier * (1.0 + this.speedNoise + trackingScale) * phaseScale;
        double maxYaw = Math.min(87.48002, Math.max(this.profile.peakYaw() * yawScale, Math.abs(this.targetYawVelocity) * 1.3 + 2.0) * speedScale);
        double maxPitch = Math.min(21.3000014, Math.min(Math.max(8.0, maxYaw * 0.65), Math.max(this.profile.peakPitch() * pitchScale, Math.abs(this.targetPitchVelocity) * 1.3 + 1.0) * speedScale));
        this.yawNoise = clamp(this.yawNoise * 0.69 + this.noiseRandom.nextGaussian() * 0.24, -1.0, 1.0);
        this.pitchNoise = clamp(this.pitchNoise * 0.84 + this.noiseRandom.nextGaussian() * 0.11, -1.0, 1.0);
        if (Math.abs(yawDelta) > 4.0 && (firstAim || this.impulseTicks == 0 && this.noiseRandom.nextInt(24) == 0)) {
            double impulseMagnitude = 1.05 + this.noiseRandom.nextDouble() * 0.55;
            this.impulse = !this.noiseRandom.nextBoolean() ? -impulseMagnitude : impulseMagnitude;
            this.impulseTicks = IMPULSE_SHAPE.length;
        }

        double impulseValue = 0.0;
        if (this.impulseTicks > 0) {
            impulseValue = this.impulse * IMPULSE_SHAPE[IMPULSE_SHAPE.length - this.impulseTicks];
            this.impulseTicks--;
        }

        double jitterScale = !aiming ? 1.0 : 0.45 + 0.55 * clamp(Math.hypot(yawDelta, pitchDelta) / 12.0, 0.0, 1.0);
        double yawJitter = (this.yawNoise * 0.34 + impulseValue) * jitterScale;
        double pitchJitter = (this.pitchNoise * 0.22 - impulseValue * 0.12) * jitterScale;
        double remainingYaw = wrap(targetYaw + yawJitter - currentYaw);
        double remainingPitch = clamp(targetPitch + pitchJitter, -90.0, 90.0) - currentPitch;
        double deadZone = Math.max(step * 0.52, 0.055);
        double accelerationScale = distanceScale * movementScale * phaseScale * (1.0 + this.speedNoise * 0.5);
        double maxYawAcceleration = Math.min(69.955752, Math.max(4.0, this.profile.accelerationYaw() * yawScale) * accelerationScale);
        double maxPitchAcceleration = Math.min(20.4, Math.max(2.0, this.profile.accelerationPitch() * pitchScale) * accelerationScale);
        double maxYawJerk = Math.min(89.1643825, Math.max(6.0, this.profile.jerkYaw() * yawScale) * accelerationScale);
        double maxPitchJerk = Math.min(32.1, Math.max(3.0, this.profile.jerkPitch() * pitchScale) * accelerationScale);
        double yawStep = limitStep(wrap(curveYaw + yawJitter - currentYaw), remainingYaw, this.yawVelocity, maxYaw, maxYawAcceleration, maxYawJerk, deadZone, this.targetYawVelocity, this.yawAcceleration);
        double pitchStep = limitStep(curvePitch + pitchJitter - currentPitch, remainingPitch, this.pitchVelocity, maxPitch, maxPitchAcceleration, maxPitchJerk, deadZone, this.targetPitchVelocity, this.pitchAcceleration);
        this.yawAcceleration = yawStep - this.yawVelocity;
        this.pitchAcceleration = pitchStep - this.pitchVelocity;
        this.yawVelocity = yawStep;
        this.pitchVelocity = pitchStep;
        if (Math.abs(remainingYaw) <= deadZone) {
            this.yawRemainder = 0.0;
        }

        if (Math.abs(remainingPitch) <= deadZone) {
            this.pitchRemainder = 0.0;
        }

        double quantizedYaw = quantize(yawStep + this.yawRemainder, step, -maxYaw, maxYaw);
        double quantizedPitch = quantize(pitchStep + this.pitchRemainder, step, Math.max(-maxPitch, -90.0F - currentPitch), Math.min(maxPitch, 90.0F - currentPitch));
        this.yawRemainder = !(Math.abs(remainingYaw) <= deadZone) ? clamp(yawStep + this.yawRemainder - quantizedYaw, -step, step) : 0.0;
        this.pitchRemainder = !(Math.abs(remainingPitch) <= deadZone) ? clamp(pitchStep + this.pitchRemainder - quantizedPitch, -step, step) : 0.0;
        this.lastRotationTick = tick;
        return this.lastRotation = new Rotation((float)(currentYaw + quantizedYaw), (float)(currentPitch + quantizedPitch));
    }

    public static double limitStep(double desired, double remaining, double velocity, double maxSpeed, double maxAcceleration, double maxJerk, double deadZone, double targetVelocity, double acceleration) {
        if (!(Math.abs(remaining) <= deadZone)) {
            double goal = clamp(desired + targetVelocity * 0.15, -maxSpeed, maxSpeed);
            double desiredAcceleration = clamp(goal - velocity, -maxAcceleration, maxAcceleration);
            double jerkLimited = acceleration + clamp(desiredAcceleration - acceleration, -maxJerk, maxJerk);
            double accelerated = velocity + clamp(jerkLimited, -maxAcceleration, maxAcceleration);
            return clamp(accelerated, -Math.min(maxSpeed, Math.abs(remaining) + 0.24), Math.min(maxSpeed, Math.abs(remaining) + 0.24));
        } else {
            return 0.0;
        }
    }

    public FunTimeEasing nextEasing() {
        if (this.easingIndex >= this.easings.length) {
            FunTimeEasing previous = this.easings[this.easings.length - 1];

            for (int index = this.easings.length - 1; index > 0; index--) {
                int other = this.random.nextInt(index + 1);
                FunTimeEasing saved = this.easings[index];
                this.easings[index] = this.easings[other];
                this.easings[other] = saved;
            }

            if (this.easings[0] == previous) {
                FunTimeEasing first = this.easings[0];
                this.easings[0] = this.easings[1];
                this.easings[1] = first;
            }

            this.easingIndex = 0;
        }

        return this.easings[this.easingIndex++];
    }

    public static double carryVelocity(double delta, double velocity) {
        return !(delta * velocity <= 0.0) && !(Math.abs(delta) > Math.abs(velocity) * 2.0 + 8.0) ? Math.copySign(Math.min(Math.abs(delta), Math.abs(velocity)), delta) : 0.0;
    }

    public static double distanceFactor(double distance) {
        double normalized = (Math.max(0.0, distance) - 2.6) / 1.65;
        return 0.86 + 0.14 * Math.exp(-normalized * normalized);
    }

    public static double quantize(double value, double step, double minimum, double maximum) {
        return clamp(Math.round(value / step), Math.ceil(minimum / step), Math.floor(maximum / step)) * step;
    }

    public static double wrap(double angle) {
        return angle - Math.floor((angle + 180.0) / 360.0) * 360.0;
    }

    public static double pointDistance(Point from, Point to) {
        return Math.sqrt(Math.pow(from.x - to.x, 2.0) + Math.pow(from.y - to.y, 2.0) + Math.pow(from.z - to.z, 2.0));
    }

    public static double lerp(double from, double to, double progress) {
        return from + (to - from) * progress;
    }

    public static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
    public record Point(double x, double y, double z) {}
    public record Rotation(float yaw, float pitch) {}
    public record Motion(double distance, double speed, double fallDistance, double swing,
                         double targetSpeed, double verticalSpeed, double closingSpeed) {}
    private enum GazePhase { AIM, RELEASE }
}
