package ru.recoin.common.util.mining;

public record Rotation(float yaw, float pitch) {
    public float getYaw() { return yaw; }
    public float getPitch() { return pitch; }
}
