package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.util.concurrent.ThreadLocalRandom;

public final class CrystalSmoothMode extends AngleSmoothMode {
    private final float minYawSpeed;
    private final float maxYawSpeed;
    private final float minPitchSpeed;
    private final float maxPitchSpeed;
    private float yawSpeed;
    private float pitchSpeed;

    public CrystalSmoothMode() {
        this(34.0F, 46.0F, 16.0F, 25.0F);
        yawSpeed = 38.0F;
        pitchSpeed = 20.0F;
    }

    public CrystalSmoothMode(float minYawSpeed, float maxYawSpeed, float minPitchSpeed, float maxPitchSpeed) {
        super("Crystal");
        this.minYawSpeed = minYawSpeed;
        this.maxYawSpeed = maxYawSpeed;
        this.minPitchSpeed = minPitchSpeed;
        this.maxPitchSpeed = maxPitchSpeed;
        yawSpeed = (minYawSpeed + maxYawSpeed) / 2.0F;
        pitchSpeed = (minPitchSpeed + maxPitchSpeed) / 2.0F;
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
        if (target == null) return current;
        if (current == null) current = AngleUtil.cameraAngle();

        Angle delta = AngleUtil.calculateDelta(current, target);
        yawSpeed += (random(minYawSpeed, maxYawSpeed) - yawSpeed) * 0.28F;
        pitchSpeed += (random(minPitchSpeed, maxPitchSpeed) - pitchSpeed) * 0.28F;

        float yawDistance = Math.abs(delta.getYaw());
        float yawLimit = yawDistance <= 6.0F
                ? Math.min(yawDistance, 1.75F)
                : Math.min(yawSpeed, Math.max(1.5F, yawDistance * 0.62F));
        float pitchLimit = Math.min(pitchSpeed, Math.max(1.0F, Math.abs(delta.getPitch()) * 0.58F));
        float yaw = current.getYaw() + MathHelper.clamp(delta.getYaw(), -yawLimit, yawLimit);
        float pitch = current.getPitch() + MathHelper.clamp(delta.getPitch(), -pitchLimit, pitchLimit);
        return new Angle(yaw, MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }

    private float random(float min, float max) {
        return ThreadLocalRandom.current().nextFloat(min, max);
    }
}
