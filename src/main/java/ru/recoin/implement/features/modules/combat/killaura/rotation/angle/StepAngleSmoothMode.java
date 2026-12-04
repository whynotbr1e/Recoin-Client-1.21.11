package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.combat.CombatRandom;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

@Getter
@Setter
public class StepAngleSmoothMode extends AngleSmoothMode {
    private float aimYawSpeed;
    private float aimPitchSpeed;
    private float resetYawSpeed;
    private float resetPitchSpeed;

    public StepAngleSmoothMode(String name, float aimYawSpeed, float aimPitchSpeed, float resetYawSpeed, float resetPitchSpeed) {
        super(name);
        setSpeeds(aimYawSpeed, aimPitchSpeed, resetYawSpeed, resetPitchSpeed);
    }

    public StepAngleSmoothMode setSpeeds(float aimYawSpeed, float aimPitchSpeed, float resetYawSpeed, float resetPitchSpeed) {
        this.aimYawSpeed = aimYawSpeed;
        this.aimPitchSpeed = aimPitchSpeed;
        this.resetYawSpeed = resetYawSpeed;
        this.resetPitchSpeed = resetPitchSpeed;
        return this;
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle) {
        return resetStep(currentAngle, targetAngle);
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        return aimStep(currentAngle, targetAngle, entity);
    }

    protected Angle aimStep(Angle currentAngle, Angle targetAngle, Entity entity) {
        return step(currentAngle, targetAngle, aimYawSpeed, aimPitchSpeed);
    }

    protected Angle resetStep(Angle currentAngle, Angle cameraAngle) {
        if (!ServerUtil.isHolyWorld() && (ServerUtil.isSpookyTime() || ServerUtil.isFunTime())) {
            float speed = CombatRandom.randomFloat(2.0F, 2.4F) * 5.0F;
            Angle randomized = new Angle(cameraAngle.getYaw() + (float) (Math.random() * 1.0D - 0.5D),
                    cameraAngle.getPitch() + (float) (Math.random() * 1.0D - 0.5D));
            return step(currentAngle, randomized, speed, speed);
        }
        return step(currentAngle, cameraAngle, resetYawSpeed, resetPitchSpeed);
    }

    public static Angle step(Angle current, Angle target, float yawSpeed, float pitchSpeed) {
        float yawDelta = MathHelper.wrapDegrees(target.getYaw() - current.getYaw());
        float pitchDelta = target.getPitch() - current.getPitch();
        float yawLimit = Math.min(Math.abs(yawDelta), yawSpeed + CombatRandom.randomBetween(0.0F, 3.0F));
        float pitchLimit = Math.min(Math.abs(pitchDelta), pitchSpeed + CombatRandom.randomBetween(0.0F, 3.0F));
        float yawStep = RotationMath.snapDelta(MathHelper.clamp(yawDelta, -yawLimit, yawLimit));
        float pitchStep = RotationMath.snapDelta(MathHelper.clamp(pitchDelta, -pitchLimit, pitchLimit));
        return new Angle(current.getYaw() + yawStep, MathHelper.clamp(current.getPitch() + pitchStep, -90.0F, 90.0F));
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
