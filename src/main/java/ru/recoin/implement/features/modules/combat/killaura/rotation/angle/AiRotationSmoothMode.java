package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.ai.NeuroRotation;

public final class AiRotationSmoothMode extends AngleSmoothMode {
    public AiRotationSmoothMode() {
        super("Neuro");
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        Aura aura = Aura.getInstance();
        if (aura == null || targetAngle == null) return currentAngle;
        if (NeuroRotation.isRecording()) return currentAngle;
        if (entity == null) {
            Angle returned = NeuroRotation.returnTo(currentAngle, targetAngle);
            if (returned != null) return returned;
            float yawDelta = MathHelper.wrapDegrees(targetAngle.getYaw() - currentAngle.getYaw());
            float pitchDelta = targetAngle.getPitch() - currentAngle.getPitch();
            return new Angle(
                    currentAngle.getYaw() + MathHelper.clamp(yawDelta * 0.28F, -12.0F, 12.0F),
                    MathHelper.clamp(currentAngle.getPitch() + MathHelper.clamp(pitchDelta * 0.28F, -9.0F, 9.0F),
                            -90.0F, 90.0F)
            );
        }
        if (!(entity instanceof LivingEntity living) || !NeuroRotation.ensureRunning()) {
            float yawDelta = MathHelper.wrapDegrees(targetAngle.getYaw() - currentAngle.getYaw());
            float pitchDelta = targetAngle.getPitch() - currentAngle.getPitch();
            return new Angle(
                    currentAngle.getYaw() + MathHelper.clamp(yawDelta, -35.0F, 35.0F),
                    MathHelper.clamp(currentAngle.getPitch() + MathHelper.clamp(pitchDelta, -25.0F, 25.0F), -90.0F, 90.0F)
            );
        }
        return NeuroRotation.predict(currentAngle, living);
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
