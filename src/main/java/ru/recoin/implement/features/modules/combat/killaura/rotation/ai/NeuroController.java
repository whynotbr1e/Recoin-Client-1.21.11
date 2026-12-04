package ru.recoin.implement.features.modules.combat.killaura.rotation.ai;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

final class NeuroController {
    private NeuroModel.State state;
    private final NeuroFeatures features = new NeuroFeatures();
    private float freeze = 20;
    private float stalled;
    private float targetYaw;
    private float targetPitch;
    private float errorYaw;
    private float errorPitch;
    private float previousErrorYaw;
    private float previousErrorPitch;
    private float stepYaw;
    private float stepPitch;
    private float olderStepYaw;
    private float olderStepPitch;
    private float halfYaw = 5;
    private float halfPitch = 15;
    private double distance = 3;
    private boolean onTarget;

    void reset() { state = null; stalled = 0; freeze = 20; }
    void attacked() { freeze = 0; }

    float[] step(NeuroModel model, float yaw, float pitch, float desiredYaw, float desiredPitch,
                 float widthYaw, float widthPitch, double targetDistance, float progress, float gcd,
                 float temperature, int candidates, float speed, Vec3d relative, boolean ground, boolean sprint) {
        if (state == null) {
            state = model.state();
            targetYaw = desiredYaw;
            targetPitch = desiredPitch;
            errorYaw = previousErrorYaw = MathHelper.wrapDegrees(desiredYaw - yaw);
            errorPitch = previousErrorPitch = desiredPitch - pitch;
            if (model.features() == NeuroModel.FEATURES) {
                stepYaw = stepPitch = olderStepYaw = olderStepPitch = 0;
                onTarget = false;
                features.reset();
            }
        }
        halfYaw = Math.max(0.5f, widthYaw);
        halfPitch = Math.max(0.5f, widthPitch);
        distance = targetDistance;
        float targetVelocityYaw = MathHelper.wrapDegrees(desiredYaw - targetYaw);
        float targetVelocityPitch = desiredPitch - targetPitch;
        targetYaw = desiredYaw;
        targetPitch = desiredPitch;
        float wantedYaw = MathHelper.wrapDegrees(desiredYaw - yaw);
        float wantedPitch = desiredPitch - pitch;
        float[] input = {
                transform(errorYaw), transform(errorPitch),
                transform(MathHelper.wrapDegrees(errorYaw - previousErrorYaw)), transform(errorPitch - previousErrorPitch),
                transform(targetVelocityYaw), transform(targetVelocityPitch),
                transform(stepYaw), transform(stepPitch), transform(olderStepYaw), transform(olderStepPitch),
                transform(errorYaw / halfYaw), transform(errorPitch / halfPitch),
                (float) Math.log(Math.max(distance, 0.05) + 0.5) / 2,
                (float) Math.log(halfYaw) / 3,
                onTarget ? 1 : 0,
                freeze / 20,
                stalled / model.freezeCut()
        };
        if (model.features() == NeuroModel.FEATURES) {
            input = Arrays.copyOf(input, model.features());
            features.append(input, relative, yaw, pitch, wantedYaw, wantedPitch, halfYaw, halfPitch, gcd, ground, sprint);
        }
        float[] output = model.forward(input, state);
        float selectedYaw = 0;
        float selectedPitch = 0;
        boolean forced = stalled >= model.freezeCut();
        if (forced || ThreadLocalRandom.current().nextFloat() >= NeuroModel.sigmoid(output[0])) {
            float best = Float.MAX_VALUE;
            for (int i = 0; i < candidates; i++) {
                int base = 1 + model.sampleMix(output) * 6;
                float correlation = (float) Math.tanh(output[base + 5]) * 0.95f;
                float independent = (float) Math.sqrt(Math.max(0, 1 - correlation * correlation));
                float gaussianYaw = (float) ThreadLocalRandom.current().nextGaussian();
                float gaussianPitch = correlation * gaussianYaw + independent * (float) ThreadLocalRandom.current().nextGaussian();
                float sampleYaw = quantize(speed * model.sample(output[base + 1], output[base + 3], true, gaussianYaw, temperature), gcd);
                float samplePitch = quantize(speed * model.sample(output[base + 2], output[base + 4], false, gaussianPitch, temperature), gcd);
                float score = Math.abs((float) Math.hypot(MathHelper.wrapDegrees(wantedYaw - sampleYaw) / halfYaw,
                        (wantedPitch - samplePitch) / halfPitch) - progress);
                if (score < best) {
                    best = score;
                    selectedYaw = sampleYaw;
                    selectedPitch = samplePitch;
                }
            }
        }
        if (forced && selectedYaw == 0 && selectedPitch == 0) {
            if (Math.abs(wantedYaw) >= Math.abs(wantedPitch)) selectedYaw = Math.copySign(gcd, wantedYaw);
            else selectedPitch = Math.copySign(gcd, wantedPitch);
        }
        stalled = selectedYaw == 0 && selectedPitch == 0 ? stalled + 1 : 0;
        float newPitch = MathHelper.clamp(pitch + selectedPitch, -90, 90);
        selectedPitch = newPitch - pitch;
        olderStepYaw = stepYaw;
        olderStepPitch = stepPitch;
        stepYaw = selectedYaw;
        stepPitch = selectedPitch;
        if (model.features() == NeuroModel.FEATURES) features.observe(selectedYaw, selectedPitch);
        previousErrorYaw = errorYaw;
        previousErrorPitch = errorPitch;
        errorYaw = MathHelper.wrapDegrees(desiredYaw - (yaw + selectedYaw));
        errorPitch = desiredPitch - newPitch;
        onTarget = Math.abs(errorYaw) <= halfYaw && Math.abs(errorPitch) <= halfPitch;
        freeze = Math.min(freeze + 1, 20);
        return new float[]{selectedYaw, selectedPitch};
    }

    private static float transform(float value) {
        return (float) (Math.log(value + Math.sqrt(value * value + 1)) / 3);
    }

    private static float quantize(float value, float gcd) {
        return Math.round(value / gcd) * gcd;
    }
}
