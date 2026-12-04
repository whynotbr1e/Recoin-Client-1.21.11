package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

public class HvhSmoothMode extends AngleSmoothMode {
    public HvhSmoothMode() {
        super("HVH");
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        if (targetAngle == null) return currentAngle;

        Angle delta = AngleUtil.calculateDelta(currentAngle, targetAngle);
        float yaw = currentAngle.getYaw() + MathHelper.clamp(delta.getYaw(), -180.0F, 180.0F);
        float pitch = currentAngle.getPitch() + MathHelper.clamp(delta.getPitch(), -180.0F, 180.0F);
        return new Angle(yaw, MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
