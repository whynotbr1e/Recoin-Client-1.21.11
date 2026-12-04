package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

public class SmoothMode extends AngleSmoothMode {
    private static final float YAW_SPEED = 42.0F;
    private static final float PITCH_SPEED = 22.0F;

    public SmoothMode() {
        super("Smooth");
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        if (targetAngle == null) return currentAngle;

        Angle delta = AngleUtil.calculateDelta(currentAngle, targetAngle);
        float yaw = currentAngle.getYaw() + MathHelper.clamp(delta.getYaw(), -YAW_SPEED, YAW_SPEED);
        float pitch = currentAngle.getPitch() + MathHelper.clamp(delta.getPitch(), -PITCH_SPEED, PITCH_SPEED);
        return new Angle(yaw, MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
