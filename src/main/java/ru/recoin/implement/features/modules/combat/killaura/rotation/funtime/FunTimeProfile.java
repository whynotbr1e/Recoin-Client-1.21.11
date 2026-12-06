package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;


final class FunTimeProfile {
    final int ticks;
    final double distance;
    final double speed;
    final double targetSpeed;
    final double[] yawPath;
    final double[] pitchPath;
    final double[] signedPitchPath;
    final double angle;
    final double pitchMagnitude;
    final double signedPitch;
    final double peakYaw;
    final double peakPitch;
    final double accelerationYaw;
    final double accelerationPitch;
    final double jerkYaw;
    final double jerkPitch;

    public FunTimeProfile(double distance, double speed, double targetSpeed, double[] yawSteps, double[] pitchSteps) {
        this.ticks = yawSteps.length;
        this.distance = distance;
        this.speed = speed;
        this.targetSpeed = targetSpeed;
        this.yawPath = FunTimeProfiles.cumulative(yawSteps, true);
        this.pitchPath = FunTimeProfiles.cumulative(pitchSteps, true);
        this.signedPitchPath = FunTimeProfiles.cumulative(pitchSteps, false);
        this.angle = this.yawPath[yawSteps.length];
        this.pitchMagnitude = this.pitchPath[pitchSteps.length];
        this.signedPitch = this.signedPitchPath[pitchSteps.length];
        this.peakYaw = FunTimeProfiles.peak(yawSteps, 0);
        this.peakPitch = FunTimeProfiles.peak(pitchSteps, 0);
        this.accelerationYaw = FunTimeProfiles.peak(yawSteps, 1);
        this.accelerationPitch = FunTimeProfiles.peak(pitchSteps, 1);
        this.jerkYaw = FunTimeProfiles.peak(yawSteps, 2);
        this.jerkPitch = FunTimeProfiles.peak(pitchSteps, 2);
    }

    public int ticks() {
        return this.ticks;
    }

    public double angle() {
        return this.angle;
    }

    public double pitchMagnitude() {
        return this.pitchMagnitude;
    }

    public double peakYaw() {
        return this.peakYaw;
    }

    public double peakPitch() {
        return this.peakPitch;
    }

    public double accelerationYaw() {
        return this.accelerationYaw;
    }

    public double accelerationPitch() {
        return this.accelerationPitch;
    }

    public double jerkYaw() {
        return this.jerkYaw;
    }

    public double jerkPitch() {
        return this.jerkPitch;
    }

    public double yawProgress(double progress) {
        return FunTimeProfiles.sample(this.yawPath, progress) / this.angle;
    }

    public double pitchProgress(double progress) {
        return !(this.pitchMagnitude < 0.01) ? FunTimeProfiles.sample(this.pitchPath, progress) / this.pitchMagnitude : this.yawProgress(progress);
    }

    public double pitchArc(double progress) {
        return (FunTimeProfiles.sample(this.signedPitchPath, progress) - this.signedPitch * this.yawProgress(progress)) / this.angle;
    }
}
