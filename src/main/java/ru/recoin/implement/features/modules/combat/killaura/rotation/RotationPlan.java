package ru.recoin.implement.features.modules.combat.killaura.rotation;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;

@Setter
@Getter
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RotationPlan implements QuickImports {
    Angle angle;
    Vec3d vec3d;
    Entity entity;
    AngleSmoothMode angleSmooth;
    int ticksUntilReset;
    float resetThreshold;
    boolean moveCorrection, freeCorrection, targetCorrection;

    public Angle nextRotation(Angle fromAngle, boolean isResetting) {
        Angle targetAngle;
        Angle nextAngle;
        if (isResetting) {
            targetAngle = getResetAngle(AngleUtil.fromVec2f(mc.player.getRotationClient()));
            nextAngle = angleSmooth.limitAngleChange(fromAngle, targetAngle);
        } else {
            angleSmooth.onTargetRotation();
            targetAngle = angle;
            nextAngle = angleSmooth.limitAngleChange(fromAngle, targetAngle, vec3d, entity);
        }
        return nextAngle;
    }

    public Angle getResetAngle(Angle cameraAngle) {
        return angleSmooth.getResetAngle(cameraAngle);
    }
}
