package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import java.util.random.RandomGenerator;

/** One update per Aura tick. Angles exposed to the controller are in degrees. */
final class ShardMotion {
    private static final double TURN_SPEED_MULTIPLIER = 1.65;
    private final RandomGenerator random;
    private int recovery, sampleTicks, curveTicks;
    private double bearing, speedLimit, gain, phase, modulation, frequency, depth;
    private double previousCamera = Double.NaN;
    private double elevation = 0.8;
    private final Axis yaw = new Axis(12, 0.016, 0.035);
    private final Axis pitch = new Axis(18, 0.023, 0.041);
    private final int[] pitchHistory = new int[32];
    private int historySize;
    private int lastRecovery = -1;
    private int duration, elapsed, approachTicks;
    private double skew, bend, peakSpeed, progress;
    private long previousStepSquared;

    // Measure target motion separately from the player's actual mouse steps.
    private static final class Axis {
        final double scale, exertion, recovery;
        double load, lastStep, velocity, lastTarget = Double.NaN;

        Axis(double scale, double exertion, double recovery) {
            this.scale = scale;
            this.exertion = exertion;
            this.recovery = recovery;
        }

        void reset() {
            load = lastStep = velocity = 0;
            lastTarget = Double.NaN;
        }

        void observe(double target, boolean changed) {
            if (changed || !Double.isFinite(target) || !Double.isFinite(lastTarget)) {
                velocity = 0;
            } else {
                double delta = wrap(target - lastTarget);
                double response = 0.24 + 0.48 * Math.tanh(Math.abs(delta - velocity) / scale);
                velocity += response * (delta - velocity);
            }
            lastTarget = target;
        }

        void record(double step) {
            double effort = Math.hypot(step, 0.38 * (step - lastStep)) / scale;
            double intensity = -Math.expm1(-effort);
            double rate = intensity > load ? exertion * (1 + intensity) : recovery;
            load += (intensity - load) * rate;
            lastStep = step;
        }

        double demand(double error) {
            double travel = Math.atan(Math.abs(error) / (2 * scale)) * (2 / Math.PI);
            double speed = Math.tanh(Math.abs(velocity) / (0.55 * scale));
            return Math.hypot(travel, speed);
        }
    }

    void observeTarget(double targetYaw, double targetPitch, boolean changed) {
        yaw.observe(targetYaw, changed);
        pitch.observe(targetPitch, changed);
    }

    void recordStep(double dx, double dy) {
        yaw.record(wrap(dx));
        pitch.record(dy);
    }

    ShardMotion(RandomGenerator random) {
        this.random = random;
        reset();
    }

    void reset() {
        historySize = 0;
        yaw.reset();
        pitch.reset();
        approachTicks = random.nextInt(1, 4);
        lastRecovery = -1;
        recovery = sampleTicks = curveTicks = 0;
        previousCamera = Double.NaN;
        elevation = random.nextDouble(0.25, 1.5);
        phase = random.nextDouble(Math.TAU);
        modulation = random.nextDouble(Math.TAU);
    }

    void afterHit() {
        lastRecovery = differentDelay(lastRecovery);
        recovery = lastRecovery / 2;
        sampleTicks = curveTicks = 0;
    }

    boolean beginTick(boolean changed, int ticksToHit) {
        if (changed) sampleTicks = 0;
        if (recovery > 0) {
            recovery--;
            return false;
        }
        return ticksToHit >= 0;
    }

    private int differentDelay(int previous) {
        return previous < 0 ? random.nextInt(3) : (previous + random.nextInt(1, 3)) % 3;
    }

    float follow(float current, float desired, boolean tracking) {
        if (!tracking) {
            return current + (float) wrap(desired - current);
        }
        double error = wrap(desired - current);
        // Reacquire immediately on a sharp reversal or a fast crossing.
        if (sampleTicks == 0 || Math.abs(yaw.velocity) > 2 || Math.abs(wrap(desired - bearing)) > 12
                || error * wrap(bearing - current) < 0) {
            bearing = desired;
            sampleTicks = random.nextInt(1, 4);
            speedLimit = (23 + 56 * sampleArc()) * TURN_SPEED_MULTIPLIER;
            gain = 0.42 + 0.54 * sampleArc();
        }
        sampleTicks--;
        double delta = wrap(bearing - current);
        double demand = yaw.demand(delta);
        double limit = speedLimit * (0.75 + 0.31 * demand) * (1 - 0.32 * yaw.load);
        double response = gain * TURN_SPEED_MULTIPLIER * (0.84 + 0.39 * demand) * (1 - 0.21 * yaw.load);
        double step = limit * Math.tanh(response * delta / limit)
                * (0.95 + 0.05 * Math.sin(phase + modulation + Math.atan2(yaw.velocity, limit)));
        step = Math.copySign(Math.min(Math.abs(step), Math.abs(delta)), delta);
        return (float) (current + step);
    }

    private int fatigueDelay() {
        return (int) Math.round(2 * Math.hypot(0.6 * yaw.load, 0.8 * pitch.load));
    }

    void startStroke(boolean returning) {
        duration = returning ? 1 : approachTicks;
        if (!returning) approachTicks = random.nextInt(1, 3);
        duration += returning ? (int) Math.round(pitch.load) : fatigueDelay();
        elapsed = 0;
        previousStepSquared = -1;
        progress = 0;
        skew = random.nextDouble(-0.25, 0.25);
        bend = random.nextDouble(-0.18, 0.18);
        peakSpeed = (returning ? 47 + 27 * sampleArc() : 58 + 27 * sampleArc()) * TURN_SPEED_MULTIPLIER;
    }

    // Integrate a warped cosine curve against the remaining angle so that a
    // moving endpoint does not restart the curve or force a final jump.
    double strokeFraction(double dx, double dy, double gcd) {
        double distance = Math.hypot(dx, dy);
        double t = Math.min(1.0, ++elapsed / (double) duration);
        double angle = Math.PI * t;
        double warped = angle + skew * Math.sin(angle) + bend * Math.sin(2 * angle);
        double next = t == 1 ? 1 : 0.5 - 0.5 * Math.cos(warped);
        double fraction = next == 1 ? 1 : (next - progress) / (1 - progress);
        progress = next;
        double weight = dx * dx / Math.max(1e-9, distance * distance);
        double load = weight * yaw.load + (1 - weight) * pitch.load;
        double demand = weight * yaw.demand(dx) + (1 - weight) * pitch.demand(dy);
        double limit = peakSpeed * (1 - 0.24 * load) * (0.78 + 0.32 * demand)
                * (0.92 + 0.08 * Math.cos(warped + modulation + elapsed));
        if (distance > limit) fraction = Math.min(fraction, limit / distance);
        // Avoid equal consecutive step lengths after rounding. Keep the final
        // checked ray intact, even when it requires the same step again.
        long squared = stepSquared(dx, dy, fraction, gcd);
        if (fraction < 1 && squared == previousStepSquared && distance > 2 * gcd) {
            double change = gcd / Math.max(Math.abs(dx), Math.abs(dy));
            double alternate = fraction - change;
            if (alternate <= 0 || stepSquared(dx, dy, alternate, gcd) == 0) alternate = fraction + change;
            if (alternate < 1 && alternate * distance <= limit) {
                fraction = alternate;
                squared = stepSquared(dx, dy, fraction, gcd);
            }
        }
        previousStepSquared = squared;
        return fraction;
    }

    private static long stepSquared(double dx, double dy, double fraction, double gcd) {
        long x = Math.round(dx * fraction / gcd);
        long y = Math.round(dy * fraction / gcd);
        return x * x + y * y;
    }

    float idlePitch(float yawStep, float camera) {
        double manual = Double.isNaN(previousCamera) ? 0 : wrap(camera - previousCamera);
        previousCamera = camera;
        if (curveTicks == 0) {
            curveTicks = random.nextInt(3, 12);
            frequency = random.nextDouble(0.18, 0.84) * TURN_SPEED_MULTIPLIER;
            depth = random.nextDouble(0.35, 1.45);
        }
        curveTicks--;
        double turn = Math.tanh(Math.hypot(yawStep, manual) / 22);
        modulation = (modulation + frequency * random.nextDouble(0.48, 1.32)) % Math.TAU;
        phase = (phase + frequency * Math.exp(0.35 * Math.sin(modulation)) + turn * 0.32) % Math.TAU;
        double warped = phase + depth * Math.sin(modulation + 0.4 * Math.sin(2 * phase));
        double wave = Math.atan2(Math.sin(warped), 1.4 + Math.cos(warped)) / Math.asin(1 / 1.4);
        double tremor = pitch.load * 0.12 * Math.sin(3.7 * phase + modulation);
        double goal = 0.78 + 0.69 * wave + 0.52 * turn + tremor;
        elevation += (goal - elevation) * random.nextDouble(0.26, 0.71) * (1 - 0.22 * pitch.load);
        return (float) Math.clamp(elevation - 90, -90, -88);
    }

    float varyPitch(float adjusted, double gcd) {
        // Consider nearby mouse steps only. With coarse sensitivity the same
        // short sequence may be unavoidable, so prefer the least recent one.
        float best = adjusted;
        int bestCost = Integer.MAX_VALUE;
        int direction = random.nextBoolean() ? 1 : -1;
        for (int i = 0; i <= 6; i++) {
            int offset = direction * ((i + 1) / 2) * (i % 2 == 0 ? 1 : -1);
            float candidate = (float) (adjusted + offset * gcd);
            if (candidate < -90 || candidate > -88) continue;
            int level = (int) Math.round((candidate + 90.0) / gcd);
            int cost = repeatCost(level) + Math.abs(offset);
            if (cost > 3 && gcd > 0.4) cost += random.nextInt(13);
            if (cost < bestCost) {
                best = candidate;
                bestCost = cost;
            }
            if (cost <= 1) break;
        }
        int kept = Math.min(historySize, pitchHistory.length - 1);
        System.arraycopy(pitchHistory, 0, pitchHistory, 1, kept);
        pitchHistory[0] = (int) Math.round((best + 90.0) / gcd);
        historySize = kept + 1;
        return best;
    }

    private int repeatCost(int level) {
        // A single hold can break a cycle when only three pitch levels fit.
        int hold = 0;
        if (historySize > 0 && pitchHistory[0] == level) {
            if (historySize > 1 && pitchHistory[1] == level) return 100;
            hold = 6;
        }
        int penalty = 0;
        for (int i = 0; i + 3 < historySize; i++) {
            // Equal offsets over five positions imply four identical mouse deltas.
            int offset = pitchHistory[i] - level;
            if (pitchHistory[i + 1] - pitchHistory[0] != offset
                    || pitchHistory[i + 2] - pitchHistory[1] != offset
                    || pitchHistory[i + 3] - pitchHistory[2] != offset) continue;
            if (offset == 0) return hold + 64 - i;
            if (i + 4 < historySize && pitchHistory[i + 4] - pitchHistory[3] == offset) {
                penalty = Math.max(penalty, 20 - i / 2);
            }
        }
        return hold + penalty;
    }

    double sampleArc() {
        // Warp a half-circle monotonically, retaining a margin at both hitbox edges.
        double t = random.nextDouble(Math.PI);
        double skew = random.nextDouble(-0.74, 0.74);
        double angle = Math.atan2(Math.sqrt(1 - skew * skew) * Math.sin(t), Math.cos(t) + skew);
        return 0.02 + 0.96 * angle / Math.PI;
    }

    private static double wrap(double degrees) {
        return degrees - 360 * Math.floor((degrees + 180) / 360);
    }
}
