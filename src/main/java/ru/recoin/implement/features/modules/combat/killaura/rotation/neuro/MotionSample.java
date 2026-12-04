package ru.recoin.implement.features.modules.combat.killaura.rotation.neuro;

public record MotionSample(float yawVelocity, float pitchVelocity, int component, float probability, boolean stopped) {
}
