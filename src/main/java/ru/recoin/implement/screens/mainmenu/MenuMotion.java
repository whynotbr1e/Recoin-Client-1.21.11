package ru.recoin.implement.screens.mainmenu;

final class MenuMotion {
    private float value;

    MenuMotion() {
        this(0.0F);
    }

    MenuMotion(float value) {
        reset(value);
    }

    float update(float target, float smooth, float deltaSeconds) {
        value = interpolate(value, target, smooth, deltaSeconds);
        if (Math.abs(value - target) < 0.00015F) value = target;
        return value;
    }

    static float interpolate(float value, float target, float smooth, float deltaSeconds) {
        float safeDelta = Math.min(1.0F / 30.0F, Math.max(0.0F, deltaSeconds));
        float response = 1.0F - (float) Math.exp(-20.0F * safeDelta / Math.max(0.75F, smooth));
        return value + (target - value) * response;
    }

    float value() {
        return value;
    }

    void reset(float value) {
        this.value = value;
    }
}
