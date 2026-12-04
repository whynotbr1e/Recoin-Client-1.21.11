package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

public final class WindChargeSmoothMode extends AngleSmoothMode {
    public WindChargeSmoothMode() {
        super("WindCharge");
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
        if (target == null) return current;

        Angle delta = AngleUtil.calculateDelta(current, target);
        float factor = target.getPitch() >= 85.0F ? 1.0F : 0.35F;
        float yaw = current.getYaw() + delta.getYaw() * factor;
        float pitch = current.getPitch() + (target.getPitch() - current.getPitch()) * factor;
        return new Angle(yaw, MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
