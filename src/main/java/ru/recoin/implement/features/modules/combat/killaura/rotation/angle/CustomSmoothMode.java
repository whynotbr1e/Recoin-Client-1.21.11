package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.util.concurrent.ThreadLocalRandom;


public final class CustomSmoothMode extends AngleSmoothMode {
    private long lookAwayStarted;
    private long nextLookAway;

    public CustomSmoothMode() {
        super("Custom");
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
        if (target == null) return current;
        Aura aura = Aura.getInstance();
        if (aura == null) return target;

        Angle delta = AngleUtil.calculateDelta(current, target);
        boolean attacking = entity != null;
        float yawSpeed = attacking ? aura.getCustomAttackYawSpeed() : random(aura.getCustomYawSpeedMin(), aura.getCustomYawSpeedMax());
        float pitchSpeed = attacking ? aura.getCustomAttackPitchSpeed() : random(aura.getCustomPitchSpeedMin(), aura.getCustomPitchSpeedMax());
        float length = Math.max((float) Math.hypot(Math.abs(delta.getYaw()), Math.abs(delta.getPitch())), 1.0E-4F);
        float yawStep = Math.abs(delta.getYaw() / length) * yawSpeed;
        float pitchStep = Math.abs(delta.getPitch() / length) * pitchSpeed;
        long now = System.currentTimeMillis();
        float yawNoise = (float) Math.cos(now / 40.0D) * aura.getCustomYawRandom()
                + random(-aura.getCustomYawRandom(), aura.getCustomYawRandom()) * 0.5F;
        float pitchNoise = (float) Math.sin(now / 70.0D) * aura.getCustomPitchRandom()
                + random(-aura.getCustomPitchRandom(), aura.getCustomPitchRandom()) * 0.5F;

        float yaw = current.getYaw() + MathHelper.clamp(delta.getYaw(), -yawStep, yawStep) + yawNoise;
        float pitch = current.getPitch() + MathHelper.clamp(delta.getPitch(), -pitchStep, pitchStep) + pitchNoise;
        pitch = switch (aura.getCustomPitchFollow()) {
            case "Static" -> pitch * 0.4F;
            case "Locked" -> 0.0F;
            default -> pitch;
        };
        if (aura.isCustomLookAway() && lookAway(now, aura)) pitch = -aura.getCustomLookAwayAngle();
        pitch = MathHelper.clamp(pitch + aura.getCustomPitchOffset(), aura.getCustomPitchMin(), aura.getCustomPitchMax());
        return new Angle(yaw + aura.getCustomYawOffset(), MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    private boolean lookAway(long now, Aura aura) {
        if (nextLookAway == 0L) nextLookAway = now + (long) (aura.getCustomLookAwayInterval() * 1000.0F);
        if (lookAwayStarted == 0L && now >= nextLookAway) {
            lookAwayStarted = now;
            nextLookAway = now + (long) (aura.getCustomLookAwayInterval() * 1000.0F);
        }
        if (lookAwayStarted != 0L && now - lookAwayStarted >= 260L) lookAwayStarted = 0L;
        return lookAwayStarted != 0L;
    }

    private float random(float min, float max) {
        if (max <= min) return min;
        return (float) ThreadLocalRandom.current().nextDouble(min, max);
    }

    @Override
    public Vec3d randomValue() {
        Aura aura = Aura.getInstance();
        if (aura == null) return Vec3d.ZERO;
        long now = System.currentTimeMillis();
        float speed = Math.max(0.2F, aura.getCustomOscillateSpeed());
        return new Vec3d(
                Math.sin(now / (250.0D / speed)) * aura.getCustomOscillateX(),
                Math.cos(now / (520.0D / speed)) * aura.getCustomOscillateY(),
                aura.getCustomSidePointOffset());
    }
}
