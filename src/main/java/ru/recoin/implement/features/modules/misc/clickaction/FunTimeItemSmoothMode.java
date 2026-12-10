package ru.recoin.implement.features.modules.misc.clickaction;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.wardentest.Class_5a1bdde7;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;

public final class FunTimeItemSmoothMode extends AngleSmoothMode {
    private final Class_5a1bdde7 turn = new Class_5a1bdde7();

    public FunTimeItemSmoothMode() {
        super("FunTimeItem");
        turn.方彄(true);
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
        if (target == null) return current;
        float[] result = turn.方彆(current.getYaw(), current.getPitch(), target.getYaw(), target.getPitch());
        return new Angle(result[0], result[1]);
    }

    @Override
    public boolean snapsSensitivity() {
        return false;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
