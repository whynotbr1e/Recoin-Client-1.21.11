package ru.recoin.implement.features.modules.combat.killaura.rotation.frame;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import ru.recoin.common.util.combat.CombatRandom;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.StepAngleSmoothMode;

public abstract class FrameStepSmoothMode extends StepAngleSmoothMode {
    private static final double FRAME_NANOS = 1.0E9D / 60.0D;
    private static final int MAX_FRAMES_PER_TICK = 3;
    protected static final double FRAME_MS = 1000.0D / 60.0D;
    protected static final float FRAME_SECONDS = 1.0F / 60.0F;

    protected float simYaw;
    protected float simPitch;
    private long lastFrameNanos;
    private double pendingFrames;
    private int ticksSinceRotate = Integer.MAX_VALUE / 2;
    private int aimTicks = 2;
    private boolean rotated;
    private double frameShiftMs;

    protected FrameStepSmoothMode(String name) {
        super(name, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    protected abstract void frame(LivingEntity target);

    protected void idleFrame() {
    }

    public void resetState() {
        ticksSinceRotate = Integer.MAX_VALUE / 2;
        lastFrameNanos = 0L;
        pendingFrames = 0.0D;
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle) {
        begin(currentAngle);
        int frames = frames();
        for (int i = 0; i < frames; i++) {
            frameShiftMs = (frames - 1 - i) * FRAME_MS;
            idleFrame();
        }
        frameShiftMs = 0.0D;
        if (rotated) {
            ticksSinceRotate = 0;
            return result();
        }
        if (++ticksSinceRotate <= aimTicks) return currentAngle;
        return resetStep(currentAngle, targetAngle);
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, net.minecraft.util.math.Vec3d vec3d, Entity entity) {
        begin(currentAngle);
        LivingEntity living = entity instanceof LivingEntity livingEntity ? livingEntity : null;
        int frames = frames();
        for (int i = 0; i < frames; i++) {
            frameShiftMs = (frames - 1 - i) * FRAME_MS;
            if (living != null) frame(living);
            else idleFrame();
        }
        frameShiftMs = 0.0D;
        ticksSinceRotate = rotated ? 0 : ticksSinceRotate + 1;
        return result();
    }

    protected void rotate(float yaw, float pitch, float aimYawSpeed, float aimPitchSpeed,
                          float resetYawSpeed, float resetPitchSpeed, int aimTicks) {
        setSpeeds(aimYawSpeed, aimPitchSpeed, resetYawSpeed, resetPitchSpeed);
        this.aimTicks = aimTicks;
        Angle next = step(new Angle(simYaw, simPitch), new Angle(yaw, pitch), aimYawSpeed, aimPitchSpeed);
        simYaw = next.getYaw();
        simPitch = MathHelper.clamp(next.getPitch(), -90.0F, 90.0F);
        rotated = true;
    }

    protected void applyDelta(float yawDelta, float pitchDelta) {
        float pitch = MathHelper.clamp(simPitch + pitchDelta, -89.0F, 89.0F);
        float resetYawSpeed = CombatRandom.randomLerp(10.0F, 15.0F);
        float resetPitchSpeed = CombatRandom.randomLerp(6.0F, 10.0F);
        rotate(simYaw + yawDelta, pitch, Math.abs(yawDelta) + 0.1F, Math.abs(pitchDelta) + 0.1F, resetYawSpeed, resetPitchSpeed, 2);
    }

    protected double elapsedMs() {
        return AuraAttackClock.getElapsedMs() - frameShiftMs;
    }

    protected boolean hasCooldownPassed(long offset) {
        return mc.player != null && elapsedMs() >= AuraAttackClock.getCooldownMs() + offset;
    }

    protected boolean hasElapsed(long ms) {
        return elapsedMs() >= ms;
    }

    protected float cooldownProgress() {
        if (mc.player == null) return 0.0F;
        return Math.min((float) elapsedMs() / (float) AuraAttackClock.getCooldownMs(), 1.0F);
    }

    protected Aura aura() {
        return Aura.getInstance();
    }

    protected float attackRange() {
        Aura aura = aura();
        return aura == null ? 3.0F : aura.getAttackDistance();
    }

    private void begin(Angle currentAngle) {
        simYaw = currentAngle.getYaw();
        simPitch = currentAngle.getPitch();
        rotated = false;
    }

    private Angle result() {
        return new Angle(simYaw, simPitch);
    }

    private int frames() {
        long now = System.nanoTime();
        if (lastFrameNanos == 0L) {
            lastFrameNanos = now;
            return 1;
        }
        pendingFrames += (now - lastFrameNanos) / FRAME_NANOS;
        lastFrameNanos = now;
        int frames = (int) Math.min(pendingFrames, MAX_FRAMES_PER_TICK);
        pendingFrames = Math.min(pendingFrames - frames, 1.0D);
        return frames;
    }
}
