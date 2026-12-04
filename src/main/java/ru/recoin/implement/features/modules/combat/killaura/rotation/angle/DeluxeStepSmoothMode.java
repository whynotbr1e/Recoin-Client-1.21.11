package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

public class DeluxeStepSmoothMode extends AngleSmoothMode {
    private final float yawStep;
    private final float pitchStep;
    private final float returnYawStep;
    private final float returnPitchStep;

    public DeluxeStepSmoothMode(float yawStep, float pitchStep, float returnYawStep, float returnPitchStep) {
        super("DeluxeStep");
        this.yawStep = yawStep;
        this.pitchStep = pitchStep;
        this.returnYawStep = returnYawStep;
        this.returnPitchStep = returnPitchStep;
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle) {
        float yawError = MathHelper.wrapDegrees(targetAngle.getYaw() - currentAngle.getYaw());
        float pitchError = targetAngle.getPitch() - currentAngle.getPitch();
        if (Math.abs(yawError) <= returnYawStep && Math.abs(pitchError) <= returnPitchStep) {
            return targetAngle;
        }
        return step(currentAngle, yawError, pitchError, returnYawStep, returnPitchStep);
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        float yawError = MathHelper.wrapDegrees(targetAngle.getYaw() - currentAngle.getYaw());
        float pitchError = targetAngle.getPitch() - currentAngle.getPitch();
        return step(currentAngle, yawError, pitchError, yawStep, pitchStep);
    }

    private static Angle step(Angle current, float yawError, float pitchError, float yawLimit, float pitchLimit) {
        float clampedYawStep = Math.min(Math.abs(yawError), yawLimit);
        float clampedPitchStep = Math.min(Math.abs(pitchError), pitchLimit);
        float yaw = current.getYaw() + RotationMath.snapDelta(MathHelper.clamp(yawError, -clampedYawStep, clampedYawStep));
        float pitch = MathHelper.clamp(current.getPitch() + RotationMath.snapDelta(MathHelper.clamp(pitchError, -clampedPitchStep, clampedPitchStep)), -90.0F, 90.0F);
        return new Angle(yaw, pitch);
    }

    @Override
    public boolean snapsSensitivity() {
        return true;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
