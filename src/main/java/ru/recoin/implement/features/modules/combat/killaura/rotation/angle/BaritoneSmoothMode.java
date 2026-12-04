package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.util.concurrent.ThreadLocalRandom;

public class BaritoneSmoothMode extends AngleSmoothMode {
    private final float minSpeed;
    private final float maxSpeed;
    private final float smoothFactor;
    private float currentSpeed;

    public BaritoneSmoothMode() {
        this(20.0F, 35.0F, 0.30F);
    }

    public BaritoneSmoothMode(float minSpeed, float maxSpeed, float smoothFactor) {
        super("Baritone");
        this.minSpeed = minSpeed;
        this.maxSpeed = maxSpeed;
        this.smoothFactor = smoothFactor;
        this.currentSpeed = minSpeed;
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        if (targetAngle == null) return currentAngle;
        Angle current = currentAngle != null ? currentAngle : AngleUtil.cameraAngle();
        Angle delta = AngleUtil.calculateDelta(current, targetAngle);
        float yawDelta = delta.getYaw();
        float pitchDelta = delta.getPitch();
        float distance = (float) Math.hypot(yawDelta, pitchDelta);
        if (distance < 0.01F) return current;

        float targetSpeed = minSpeed + ThreadLocalRandom.current().nextFloat() * (maxSpeed - minSpeed);
        currentSpeed += (targetSpeed - currentSpeed) * smoothFactor;
        float step = Math.min(distance, currentSpeed);
        float yawStep = yawDelta / distance * step;
        float pitchStep = pitchDelta / distance * step;
        return new Angle(current.getYaw() + yawStep, MathHelper.clamp(current.getPitch() + pitchStep, -90.0F, 90.0F));
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
