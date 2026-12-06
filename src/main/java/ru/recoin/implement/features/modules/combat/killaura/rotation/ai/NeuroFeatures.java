package ru.recoin.implement.features.modules.combat.killaura.rotation.ai;

import net.minecraft.util.math.Vec3d;

/** Expanded input order is shared with features() in train_aura.py. */
final class NeuroFeatures {
    private static final int WINDOW = 5;
    private final float[] yawHistory = new float[WINDOW];
    private final float[] pitchHistory = new float[WINDOW];
    private Vec3d previousPosition;
    private Vec3d previousVelocity;
    private int next;
    private int age;

    void reset() {
        previousPosition = null;
        previousVelocity = null;
        next = age = 0;
    }

    void append(float[] input, Vec3d relative, float yaw, float pitch, float errorYaw, float errorPitch,
                float halfYaw, float halfPitch, float gcd, boolean ground, boolean sprint) {
        Vec3d velocity = previousPosition == null ? Vec3d.ZERO : relative.subtract(previousPosition);
        Vec3d acceleration = previousVelocity == null ? Vec3d.ZERO : velocity.subtract(previousVelocity);
        double radians = Math.toRadians(yaw);
        double sin = Math.sin(radians), cos = Math.cos(radians);
        putLocal(input, 17, relative, sin, cos);
        putLocal(input, 20, velocity, sin, cos);
        putLocal(input, 23, acceleration, sin, cos);
        previousVelocity = previousPosition == null ? null : velocity;
        previousPosition = relative;

        input[26] = transform(errorYaw);
        input[27] = transform(errorPitch);
        input[28] = transform(1.0 - Math.abs(errorYaw) / halfYaw);
        input[29] = transform(1.0 - Math.abs(errorPitch) / halfPitch);
        input[30] = (float) (Math.log(halfPitch) / 3);
        input[31] = transform(gcd);
        int third = (next + WINDOW - 3) % WINDOW;
        input[32] = age >= 3 ? transform(yawHistory[third]) : 0;
        input[33] = age >= 3 ? transform(pitchHistory[third]) : 0;
        summarize(input, 34, yawHistory);
        summarize(input, 35, pitchHistory);
        input[38] = age / 40.0F;
        input[39] = ground ? 1 : 0;
        input[40] = sprint ? 1 : 0;
        input[41] = pitch / 90.0F;
    }

    void observe(float yaw, float pitch) {
        yawHistory[next] = yaw;
        pitchHistory[next] = pitch;
        next = (next + 1) % WINDOW;
        age = Math.min(age + 1, 40);
    }

    private void summarize(float[] input, int index, float[] history) {
        int size = Math.min(age, WINDOW);
        int first = (next + WINDOW - size) % WINDOW;
        double squared = 0;
        int flips = 0;
        float previous = 0;
        for (int i = 0; i < size; i++) {
            float value = history[(first + i) % WINDOW];
            squared += (double) value * value;
            if (value * previous < 0) flips++;
            previous = value;
        }
        input[index] = transform(Math.sqrt(squared / Math.max(size, 1)));
        input[index + 2] = flips / 4.0F;
    }

    private static void putLocal(float[] input, int index, Vec3d vector, double sin, double cos) {
        input[index] = transform(vector.x * cos + vector.z * sin);
        input[index + 1] = transform(vector.y);
        input[index + 2] = transform(vector.z * cos - vector.x * sin);
    }

    private static float transform(double value) {
        double magnitude = Math.abs(value);
        return (float) Math.copySign(Math.log(magnitude + Math.sqrt(magnitude * magnitude + 1)) / 3, value);
    }
}
