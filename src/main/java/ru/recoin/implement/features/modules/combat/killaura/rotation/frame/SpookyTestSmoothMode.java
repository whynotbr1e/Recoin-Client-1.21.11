package ru.recoin.implement.features.modules.combat.killaura.rotation.frame;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.combat.AimPoints;
import ru.recoin.common.util.combat.CombatEasing;
import ru.recoin.common.util.combat.CombatRandom;
import ru.recoin.common.util.combat.CombatRaycast;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.implement.features.modules.combat.BackTrack;

public class SpookyTestSmoothMode extends FrameStepSmoothMode {
    public static final String NAME = "SpookyTime";
    private static final float FRAMES_PER_TICK = 3.0F;
    private static final float FRAME_SPEED_SMOOTH = (float) (1.0D - Math.pow(0.7D, 1.0D / 3.0D));
    private float rotationYaw;
    private float rotationPitch;
    private float currentSpeedPitch = 6.0F;

    public SpookyTestSmoothMode() {
        super(NAME);
    }

    @Override
    protected void frame(LivingEntity target) {
        double rayDistance = CombatRaycast.rayDistance(target, simYaw, simPitch);
        Vec3d eye = mc.player.getEyePos();
        Vec3d probe = eye.add(RotationMath.lookVector(simYaw, simPitch).multiply(0.1D));
        Box shrunk = target.getBoundingBox().expand(-0.1F);
        Vec3d closest = CombatRaycast.clampToBox(probe, shrunk);
        float[] closestRotation = RotationMath.rotationArrayTo(closest);
        float[] reachRotation = rayDistance > 3.1F
                ? RotationMath.rotationArrayTo(CombatRaycast.clampToBox(eye, target.getBoundingBox()))
                : closestRotation;
        float[] rotation = AimPoints.canSee(mc.player, closest)
                ? reachRotation
                : RotationMath.rotationArrayTo(AimPoints.getAimPoint(target, attackRange(), true));
        rotation = rotation.clone();

        float speedScale = CombatRandom.randomBoolean() ? CombatRandom.randomLerp(0.3F, 0.4F) : CombatRandom.randomLerp(0.6F, 0.8F);
        float blend = CombatRandom.randomFloat(0.0F, 1.0F);
        float baseSpeed = CombatRandom.randomLerp(50.0F, 55.0F);
        float yawSpeed = MathHelper.lerp(blend, baseSpeed, 0.1F);
        boolean pitchFacing = CombatRaycast.isPitchFacing(target, MathHelper.wrapDegrees(simYaw));
        boolean yawFacing = CombatRaycast.isYawFacing(target, rotationPitch);
        if (yawFacing && 3.1D > rayDistance) rotation[1] = rotationPitch;

        float finalYawSpeed = speedScale * yawSpeed;
        if (pitchFacing) finalYawSpeed *= 0.5F;

        float progress = cooldownProgress();
        rotation[0] += CombatRandom.randomLerp(-0.14F, 0.14F);
        rotation[1] += CombatRandom.randomLerp(-0.14F, 0.14F);
        float yawDelta = MathHelper.wrapDegrees(rotation[0] - simYaw);
        float easedYaw = (float) CombatEasing.BOUNCE_IN_OUT.ease(progress) * yawDelta + simYaw;
        float easedDelta = MathHelper.wrapDegrees(easedYaw - simYaw);
        float pitch = MathHelper.clamp(easedDelta * CombatRandom.randomLerp(0.005F, 0.04F) + rotation[1], -89.0F, 89.0F);
        rotationYaw = easedYaw;
        rotationPitch = pitch;
        float targetSpeedPitch = rayIntersects(target) ? 0.0F : CombatRandom.randomLerp(7.0F, 14.0F);
        currentSpeedPitch += (targetSpeedPitch - currentSpeedPitch) * FRAME_SPEED_SMOOTH;
        float framePitchSpeed = currentSpeedPitch / FRAMES_PER_TICK;
        float framePitch = simPitch + MathHelper.clamp(pitch - simPitch, -framePitchSpeed, framePitchSpeed);
        rotate(easedYaw, framePitch, finalYawSpeed, framePitchSpeed, CombatRandom.randomLerp(10.0F, 15.0F), CombatRandom.randomLerp(5.0F, 6.0F), 1);
    }

    private boolean rayIntersects(LivingEntity target) {
        Vec3d eyes = mc.player.getEyePos();
        Box box = BackTrack.boundingBox(target);
        return box.contains(eyes)
                || box.raycast(eyes, eyes.add(RotationMath.lookVector(simYaw, simPitch).multiply(10.0D))).isPresent();
    }

    @Override
    public void resetState() {
        super.resetState();
        currentSpeedPitch = 6.0F;
        if (mc.player != null) {
            rotationYaw = mc.player.getYaw();
            rotationPitch = mc.player.getPitch();
        }
    }
}
