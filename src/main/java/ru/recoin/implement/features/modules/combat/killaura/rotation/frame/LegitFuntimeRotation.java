package ru.recoin.implement.features.modules.combat.killaura.rotation.frame;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.combat.CombatEasing;
import ru.recoin.common.util.combat.CombatRandom;
import ru.recoin.common.util.combat.CombatRaycast;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

public final class LegitFuntimeRotation {
    private long lastFrame = System.currentTimeMillis();
    private float yawVelocity;
    private float pitchVelocity;

    public void update(LivingEntity target, float speed) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        if (RotationController.INSTANCE.hasActiveRotation()) {
            reset();
            return;
        }
        long now = System.currentTimeMillis();
        float dt = Math.min((now - lastFrame) / 1000.0F, 0.1F);
        lastFrame = now;

        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = RotationMath.direction(yaw, pitch);
        Box box = target.getBoundingBox();
        double distance = Math.max(mc.player.distanceTo(target), 0.1F);
        Vec3d aimPoint = CombatRaycast.clampToBox(eye.add(look.multiply(distance)), box.expand(-0.1D));
        float[] rotation = RotationMath.rotationArray(eye, aimPoint);
        float yawError = MathHelper.wrapDegrees(rotation[0] - yaw);
        float yawGain = CombatRandom.randomLerp(0.55F, 0.6F);
        float pitchGain = CombatRandom.randomLerp(0.15F, 0.26F);
        double yawFactor = MathHelper.clamp(yawGain * dt * 60.0F * CombatEasing.CIRC_OUT.ease(Math.abs(yawError) / 180.0F), 0.0D, 1.0D);
        float pitchError = rotation[1] - pitch;
        double pitchFactor = MathHelper.clamp(pitchGain * dt * 60.0F * CombatEasing.QUART_IN_OUT.ease(Math.abs(pitchError) / 90.0F), 0.0D, 1.0D);
        float yawStep = (float) (yawError * yawFactor);
        float pitchStep = (float) (pitchError * pitchFactor);
        float magnitude = (float) Math.hypot(yawStep, pitchStep);
        float pitchCoupling = CombatRandom.randomLerp(0.1F, 0.15F);
        float yawCoupling = CombatRandom.randomLerp(0.1F, 0.15F);
        float yawNoise = CombatRandom.randomLerp(-0.02F, 0.02F);
        float pitchNoise = CombatRandom.randomLerp(-0.02F, 0.02F);
        float limit = dt * speed;
        if (magnitude > limit) {
            float scale = limit / magnitude;
            yawStep *= scale;
            pitchStep *= scale;
        }
        float yawWanted = yawVelocity + yawNoise + pitchStep * pitchCoupling + yawStep;
        float pitchWanted = pitchVelocity + pitchNoise + yawStep * yawCoupling + pitchStep;
        float gcd = RotationMath.sensitivityGcd();
        float yawSnapped = gcd == 0.0F ? 0.0F : gcd * Math.round(yawWanted / gcd);
        float pitchSnapped = gcd == 0.0F ? 0.0F : gcd * Math.round(pitchWanted / gcd);
        yawVelocity = yawWanted - yawSnapped;
        pitchVelocity = pitchWanted - pitchSnapped;
        mc.player.setYaw(yaw + yawSnapped);
        mc.player.setPitch(MathHelper.clamp(pitch + pitchSnapped, -89.0F, 89.0F));
    }

    public void reset() {
        lastFrame = System.currentTimeMillis();
        yawVelocity = 0.0F;
        pitchVelocity = 0.0F;
    }
}
