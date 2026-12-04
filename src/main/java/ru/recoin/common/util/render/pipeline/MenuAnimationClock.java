package ru.recoin.common.util.render.pipeline;

final class MenuAnimationClock {
    private long lastFrameNanos;
    private double seconds;
    private double frameSeconds;
    private boolean initialized;

    float sample(long now) {
        if (!initialized) {
            initialized = true;
            lastFrameNanos = now;
            return (float) seconds;
        }
        long elapsed = now - lastFrameNanos;
        lastFrameNanos = now;
        if (elapsed <= 0L) return (float) seconds;
        if (elapsed > 250_000_000L) {
            frameSeconds = 0.0;
            return (float) seconds;
        }
        double delta = Math.min(elapsed / 1_000_000_000.0, 1.0 / 30.0);
        if (frameSeconds == 0.0) frameSeconds = delta;
        frameSeconds += (delta - frameSeconds) * 0.12;
        seconds += frameSeconds;
        return (float) seconds;
    }
}
