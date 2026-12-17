package ru.recoin.common.navigation.control;

public final class SmoothTurn {
    private SmoothTurn() {}

    public static float step(float remaining, float velocity, float limit, float acceleration) {
        return step(remaining, velocity, limit, acceleration, 0.55F);
    }

    public static float step(float remaining, float velocity, float limit, float acceleration, float responsiveness) {
        if (Math.abs(remaining) < 0.001F) return 0.0F;
        float desired = Math.copySign(Math.min(Math.abs(remaining) * responsiveness,
                Math.min(limit, (float) Math.sqrt(2.0F * acceleration * Math.abs(remaining)))), remaining);
        float next = velocity + Math.clamp(desired - velocity, -acceleration, acceleration);
        if (Math.signum(next) == Math.signum(remaining) && Math.abs(next) > Math.abs(remaining)) return remaining;
        return next;
    }
}
