package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Curved orbital-arc rotation that smoothly brakes onto a slightly varied hitbox point before attack.
 */
public final class HoweMineSmoothMode extends AngleSmoothMode {
    public static final String MODE = "HoweMine";
    public static final int BRAKE_TICKS = 4;

    private static final float YAW_PRIMARY_AMP = 28.0F;
    private static final float YAW_HARMONIC_AMP = 9.0F;
    private static final float PITCH_PRIMARY_AMP = 16.0F;
    private static final float PITCH_HARMONIC_AMP = 5.0F;
    private static final float MAX_IDLE_YAW_STEP = 52.0F;
    private static final float MAX_IDLE_PITCH_STEP = 30.0F;

    private boolean initialized;
    private float brakeBlend = 1.0F;
    private float yawPhase;
    private float pitchPhase;
    private float phaseBias;
    private float yawHitBias;
    private float pitchHitBias;
    private int pendingTicks = Integer.MAX_VALUE;
    private boolean pendingInRange;

    public HoweMineSmoothMode() {
        super(MODE);
        reseedCurve(ThreadLocalRandom.current());
    }

    public void updateAttackContext(int ticksToAttack, boolean inAttackRange) {
        this.pendingTicks = ticksToAttack < 0 ? Integer.MAX_VALUE : ticksToAttack;
        this.pendingInRange = inAttackRange;
    }

    public boolean isReadyToAttack() {
        return initialized && brakeBlend <= 0.01F;
    }

    public void onAttack() {
        ThreadLocalRandom rand = ThreadLocalRandom.current();
        yawPhase += rand.nextFloat(1.3F, 2.4F);
        pitchPhase += rand.nextFloat(0.9F, 1.8F);
        phaseBias = rand.nextFloat(0.0F, (float) (Math.PI * 2.0D));
        yawHitBias = rand.nextFloat(-1.8F, 1.8F);
        pitchHitBias = rand.nextFloat(-1.2F, 1.4F);
        brakeBlend = 0.65F;
    }

    public void reset() {
        initialized = false;
        brakeBlend = 1.0F;
        pendingTicks = Integer.MAX_VALUE;
        pendingInRange = false;
        reseedCurve(ThreadLocalRandom.current());
    }

    @Override
    public void onResetComplete() {
        reset();
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d vec, Entity entity) {
        if (current == null && target == null) return AngleUtil.cameraAngle();
        if (target == null) return current;
        if (current == null) current = AngleUtil.cameraAngle();

        // Smooth return to camera when releasing target (entity == null).
        if (entity == null) {
            float yawStep = MathHelper.clamp(MathHelper.wrapDegrees(target.getYaw() - current.getYaw()), -48.0F, 48.0F);
            float pitchStep = MathHelper.clamp(target.getPitch() - current.getPitch(), -32.0F, 32.0F);
            return new Angle(
                    current.getYaw() + yawStep,
                    MathHelper.clamp(current.getPitch() + pitchStep, -89.5F, 89.5F)
            ).adjustSensitivity();
        }

        initialized = true;
        int remaining = Math.max(0, pendingTicks);
        boolean prepareAttack = pendingInRange && remaining <= BRAKE_TICKS;
        brakeBlend = MathHelper.clamp(brakeBlend + (prepareAttack ? -1.0F : 1.0F) / BRAKE_TICKS, 0.0F, 1.0F);
        if (prepareAttack) {
            brakeBlend = Math.min(brakeBlend, remaining / (float) BRAKE_TICKS);
        }

        float amplitude = brakeBlend * brakeBlend * (3.0F - 2.0F * brakeBlend);
        ThreadLocalRandom rand = ThreadLocalRandom.current();
        yawPhase += rand.nextFloat(0.32F, 0.48F);
        pitchPhase += rand.nextFloat(0.21F, 0.34F);

        float orbitYaw = YAW_PRIMARY_AMP * MathHelper.sin(yawPhase)
                + YAW_HARMONIC_AMP * MathHelper.sin(2.15F * yawPhase + phaseBias);
        float orbitPitch = PITCH_PRIMARY_AMP * MathHelper.sin(pitchPhase)
                - PITCH_HARMONIC_AMP * MathHelper.cos(0.70F * pitchPhase + phaseBias)
                + 2.5F;

        float desiredYaw = target.getYaw() + orbitYaw * amplitude + yawHitBias * (1.0F - amplitude);
        float desiredPitch = MathHelper.clamp(
                target.getPitch() + orbitPitch * amplitude + pitchHitBias * (1.0F - amplitude),
                -89.5F, 89.5F
        );

        float yawDelta = MathHelper.wrapDegrees(desiredYaw - current.getYaw());
        float pitchDelta = desiredPitch - current.getPitch();

        // Clamp orbital sweep speed outside the final strike window so turns stay fluid rather than snapping back/forth.
        if (!prepareAttack || remaining > 1) {
            float maxYaw = MAX_IDLE_YAW_STEP + rand.nextFloat(-5.0F, 6.0F);
            float maxPitch = MAX_IDLE_PITCH_STEP + rand.nextFloat(-3.0F, 4.0F);
            yawDelta = MathHelper.clamp(yawDelta, -maxYaw, maxYaw);
            pitchDelta = MathHelper.clamp(pitchDelta, -maxPitch, maxPitch);
        }

        Angle stepped = new Angle(
                current.getYaw() + yawDelta,
                MathHelper.clamp(current.getPitch() + pitchDelta, -89.5F, 89.5F)
        ).adjustSensitivity();

        return new Angle(stepped.getYaw(), MathHelper.clamp(stepped.getPitch(), -89.5F, 89.5F));
    }

    @Override
    public boolean snapsSensitivity() {
        return true;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }

    private void reseedCurve(ThreadLocalRandom rand) {
        yawPhase = rand.nextFloat(0.0F, (float) (Math.PI * 2.0D));
        pitchPhase = rand.nextFloat(0.0F, (float) (Math.PI * 2.0D));
        phaseBias = rand.nextFloat(0.0F, (float) (Math.PI * 2.0D));
        yawHitBias = rand.nextFloat(-1.6F, 1.6F);
        pitchHitBias = rand.nextFloat(-1.1F, 1.3F);
    }
}
