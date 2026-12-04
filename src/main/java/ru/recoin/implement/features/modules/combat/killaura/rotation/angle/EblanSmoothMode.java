package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.util.math.MathHelper;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.util.concurrent.ThreadLocalRandom;

public final class EblanSmoothMode extends SnapSmoothMode {
    private Angle resetAngle;

    public EblanSmoothMode() {
        super("eblan");
    }

    public void onAttack(Angle currentAngle) {
        Angle current = currentAngle != null ? currentAngle : AngleUtil.cameraAngle();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        float yawOffset = random.nextFloat(28.0F, 91.0F);
        float pitchOffset = random.nextFloat(-12.0F, 12.0F);
        resetAngle = new Angle(
                MathHelper.wrapDegrees(current.getYaw() - yawOffset),
                MathHelper.clamp(current.getPitch() + pitchOffset, -90.0F, 90.0F)
        );
    }

    @Override
    public Angle getResetAngle(Angle cameraAngle) {
        return resetAngle != null ? resetAngle : cameraAngle;
    }

    public boolean hasPendingReset() {
        return resetAngle != null;
    }

    @Override
    public void onTargetRotation() {
        resetAngle = null;
    }

    @Override
    public void onResetComplete() {
        resetAngle = null;
    }
}
