package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

public class InstantSmoothMode extends AngleSmoothMode {
    public InstantSmoothMode() {
        super("Instant");
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        return targetAngle != null ? targetAngle : currentAngle;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
