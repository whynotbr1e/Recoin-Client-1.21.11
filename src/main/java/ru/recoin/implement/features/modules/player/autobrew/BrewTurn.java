package ru.recoin.implement.features.modules.player.autobrew;

import java.util.Random;

public final class BrewTurn {
    private static final float FLICK_BASE = 5.0F;
    private static final float FLICK_PER_DEG = 0.022F;
    private static final float FLICK_SPREAD = 0.2F;
    private static final float FLICK_PACE = 0.7F;
    private static final float FLICK_MIN_DEG = 20.0F;

    private float velocity;
    private boolean flick;
    private float flickAmp;
    private float flickEnd;
    private int flickTicks;
    private int flickK;
    private float flickFrac = -1.0F;

    public float step(float current, float target, boolean wrapped, float maxSpeed, float smoothTime) {
        if (wrapped) target = current + wrap(target - current);
        smoothTime = Math.max(0.3F, smoothTime);
        float omega = 2.0F / smoothTime;
        float decay = 1.0F / (1.0F + omega + 0.48F * omega * omega + 0.235F * omega * omega * omega);
        float change = current - target;
        float limit = Math.max(0.01F, maxSpeed) * smoothTime;
        if (change > limit) change = limit;
        if (change < -limit) change = -limit;
        float temp = current - change;
        float pull = velocity + omega * change;
        velocity = (velocity - omega * pull) * decay;
        float result = temp + (change + pull) * decay;
        if (target - current > 0.0F == result > target) {
            result = target;
            velocity = 0.0F;
        }
        return result;
    }

    public float flickFraction() {
        return flickFrac;
    }

    public float stepFlick(float current, float target, boolean wrapped, float flickTime, Random random, float maxSpeed, float smoothTime) {
        if (wrapped) target = current + wrap(target - current);
        flickFrac = -1.0F;
        float delta = target - current;
        if (flick && Math.abs(delta) < 1.0E-4F) {
            float rest = wrapped ? wrap(flickEnd - current) : flickEnd - current;
            if (Math.abs(rest) <= Math.max(8.0F, 0.25F * Math.abs(flickAmp))) {
                target = current + rest;
                delta = rest;
            }
        }
        if (flick) {
            float shift = wrapped ? wrap(target - flickEnd) : target - flickEnd;
            if (Math.abs(shift) > Math.max(8.0F, 0.25F * Math.abs(flickAmp))) flick = false;
        }
        if (!flick) {
            if (Math.abs(delta) < FLICK_MIN_DEG) return step(current, target, false, maxSpeed, smoothTime);
            flick = true;
            flickAmp = delta;
            flickEnd = target;
            flickK = 0;
            double ticks = (FLICK_BASE + FLICK_PER_DEG * Math.abs(delta)) * flickTime * FLICK_PACE
                    * (1.0 + (random.nextDouble() * 2.0 - 1.0) * FLICK_SPREAD);
            flickTicks = Math.max(2, (int) Math.round(ticks));
            velocity = 0.0F;
        }
        flickK++;
        double previous = minJerk((double) (flickK - 1) / flickTicks);
        if (flickK >= flickTicks) {
            flick = false;
            velocity = 0.0F;
            flickFrac = 1.0F;
            return target;
        }
        double now = minJerk((double) flickK / flickTicks);
        flickFrac = (float) ((now - previous) / Math.max(1.0E-6, 1.0 - previous));
        float result = current + (float) ((now - previous) * flickAmp * (1.0 + random.nextGaussian() * 0.12));
        if (target - current > 0.0F == result > target) {
            flick = false;
            velocity = 0.0F;
            flickFrac = 1.0F;
            return target;
        }
        return result;
    }

    public void reset() {
        velocity = 0.0F;
        flick = false;
        flickFrac = -1.0F;
    }

    public static float capFor(float delta, float gain, float min, float max) {
        float cap = Math.abs(delta) * gain;
        if (cap < min) cap = min;
        if (cap > max) cap = max;
        return cap;
    }

    private static double minJerk(double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        return t * t * t * (10.0 + t * (-15.0 + 6.0 * t));
    }

    private static float wrap(float angle) {
        angle %= 360.0F;
        if (angle >= 180.0F) angle -= 360.0F;
        if (angle < -180.0F) angle += 360.0F;
        return angle;
    }
}
