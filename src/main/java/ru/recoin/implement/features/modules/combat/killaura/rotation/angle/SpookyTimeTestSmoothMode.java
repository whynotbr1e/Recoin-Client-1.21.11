package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

/** Adapts Winston's USpookytime rotation to Recoin's rotation plans. */
public final class SpookyTimeTestSmoothMode extends AngleSmoothMode {
    public static final String NAME = "Spookytimetest";
    private static final double[][] PRESETS = {
            {0, .52, 0}, {0, .48, 0}, {0, .55, 0}, {0, .45, 0}, {0, .5, 0},
            {0, .56, 0}, {0, .44, 0}, {.2, .52, 0}, {-.2, .52, 0},
            {0, .52, .2}, {0, .52, -.2}, {.2, .48, .2}, {.2, .48, -.2},
            {-.2, .48, .2}, {-.2, .48, -.2}, {.28, .5, 0}, {-.28, .5, 0},
            {0, .5, .28}, {0, .5, -.28}, {.16, .46, .16}, {.16, .46, -.16},
            {-.16, .46, .16}, {-.16, .46, -.16}
    };
    private Entity trackedTarget;
    private float lastYaw;
    private float lastPitch;
    private float phaseYaw;
    private float phasePitch;
    private float frequencyYaw;
    private float frequencyPitch;
    private float microBiasYaw;
    private float microBiasPitch;
    private float smoothedFactor = 0.1F;
    private float lastYawStep;
    private float lastPitchStep;
    private int phaseTicks;
    private boolean initialized;
    private int turn180Direction;
    private int last180Sign = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;

    public SpookyTimeTestSmoothMode() {
        super(NAME);
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
        if (mc.player == null || target == null) return current;
        if (entity == null) {
            float yawDelta = MathHelper.wrapDegrees(target.getYaw() - current.getYaw());
            float pitchDelta = target.getPitch() - current.getPitch();
            if (Math.abs(yawDelta) < 1.0F && Math.abs(pitchDelta) < 1.0F) {
                onResetComplete();
                return target;
            }
            Angle resetTarget = new Angle(current.getYaw() + MathHelper.clamp(yawDelta * 0.25F, -15.0F, 15.0F),
                    MathHelper.clamp(current.getPitch() + MathHelper.clamp(pitchDelta * 0.25F, -6.5F, 6.5F),
                            -89.0F, 89.0F));
            return applyRotation(current, resetTarget, 25.0F, 22.0F);
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (!initialized || trackedTarget != entity) {
            trackedTarget = entity;
            lastYaw = current.getYaw();
            lastPitch = current.getPitch();
            phaseYaw = random.nextFloat() * (float) Math.PI * 2.0F;
            phasePitch = random.nextFloat() * (float) Math.PI * 2.0F;
            smoothedFactor = 0.1F;
            lastYawStep = 0.0F;
            lastPitchStep = 0.0F;
            turn180Direction = 0;
            initialized = true;
            resetPhaseCharacteristics();
        }
        // AttackAura uses the four-argument overload with its 23-point selection.
        // Recoin passes a direction here, so resolve that world-space point explicitly.
        Aura aura = Aura.getInstance();
        Vec3d direction = aimPoint(entity, aura.getAttackDistance() + aura.getExtraAimDistance().getValue(),
                aura.ignoreWalls()).subtract(mc.player.getEyePos());
        float targetYaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float targetPitch = (float) MathHelper.clamp(
                -Math.toDegrees(Math.atan2(direction.y, Math.hypot(direction.x, direction.z))), -89.0D, 89.0D);
        float yawError = MathHelper.wrapDegrees(targetYaw - lastYaw);
        float pitchError = targetPitch - lastPitch;
        if (Math.abs(yawError) >= 150.0F) {
            if (turn180Direction == 0) {
                last180Sign = -last180Sign;
                turn180Direction = last180Sign;
            }
        } else if (Math.abs(yawError) < 45.0F) {
            turn180Direction = 0;
        }
        float effectiveYawError = yawError;
        if (turn180Direction == 1 && effectiveYawError < 0.0F) {
            effectiveYawError += 360.0F;
        } else if (turn180Direction == -1 && effectiveYawError > 0.0F) {
            effectiveYawError -= 360.0F;
        }
        float totalError = (float) Math.sqrt(effectiveYawError * effectiveYawError + pitchError * pitchError);
        Vec3d eyes = mc.player.getEyePos();
        boolean traced = entity.getBoundingBox().contains(eyes) || entity.getBoundingBox().raycast(eyes,
                eyes.add(rayVector(lastYaw, lastPitch).multiply(999.0D))).isPresent();
        if (--phaseTicks <= 0) resetPhaseCharacteristics();
        phaseYaw += frequencyYaw;
        phasePitch += frequencyPitch;
        float waveYaw = (float) (Math.sin(phaseYaw) * Math.cos(phaseYaw * 0.618F)) * microBiasYaw;
        float wavePitch = (float) (Math.cos(phasePitch) * Math.sin(phasePitch * 1.414F)) * microBiasPitch;
        float targetFactor = traced ? 0.22F + random.nextFloat() * 0.15F : 0.45F + random.nextFloat() * 0.35F;
        if (totalError > 45.0F) targetFactor *= 1.4F;
        smoothedFactor += (targetFactor - smoothedFactor) * 0.25F;
        float yawLimit = (Math.abs(effectiveYawError) > 90.0F ? 15.0F : 12.0F)
                + (float) Math.sin(phaseYaw) * 4.0F;
        float yawStep = MathHelper.clamp((effectiveYawError + waveYaw) * smoothedFactor, -yawLimit, yawLimit);
        float pitchStep = MathHelper.clamp((pitchError + wavePitch) * smoothedFactor
                * (traced ? 0.32F : 0.5F) * (mc.player.isOnGround() ? 0.85F : 0.65F), -5.5F, 5.5F);
        if (Math.abs(yawStep - lastYawStep) < 0.008F) yawStep += (random.nextFloat() - 0.5F) * 0.04F;
        if (Math.abs(pitchStep - lastPitchStep) < 0.008F) pitchStep += (random.nextFloat() - 0.5F) * 0.02F;
        yawStep = quantise(yawStep);
        pitchStep = quantise(pitchStep);
        if (Math.abs(yawStep) > Math.abs(effectiveYawError)
                && Math.signum(yawStep) == Math.signum(effectiveYawError)) {
            yawStep = quantise(effectiveYawError);
        }
        if (Math.abs(pitchStep) > Math.abs(pitchError) && Math.signum(pitchStep) == Math.signum(pitchError)) {
            pitchStep = quantise(pitchError);
        }
        lastYaw = MathHelper.wrapDegrees(lastYaw + yawStep);
        lastPitch = MathHelper.clamp(lastPitch + pitchStep, -89.0F, 89.0F);
        lastYawStep = yawStep;
        lastPitchStep = pitchStep;
        return applyRotation(current, new Angle(lastYaw, lastPitch),
                Math.abs(yawStep) + 2.0F, Math.abs(pitchStep) + 1.0F);
    }

    public Vec3d aimPoint(Entity entity, float range, boolean ignoreWalls) {
        Box box = entity.getBoundingBox(); // Winston's AuraUtil.getEffectiveBox is the live bounding box.
        Vec3d center = box.getCenter();
        Vec3d eye = mc.player.getEyePos();
        Angle orientation = RotationController.INSTANCE.getRotation();
        Vec3d selected = center;
        double best = Double.POSITIVE_INFINITY;
        for (double[] preset : PRESETS) {
            Vec3d candidate = new Vec3d(center.x + box.getLengthX() * .5D * preset[0],
                    box.minY + box.getLengthY() * preset[1],
                    center.z + box.getLengthZ() * .5D * preset[2]);
            if (eye.distanceTo(candidate) > range || (!ignoreWalls && (mc.world == null
                    || mc.world.raycast(new RaycastContext(eye, candidate, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, mc.player)).getType() != HitResult.Type.MISS))) continue;
            Vec3d direction = candidate.subtract(eye);
            float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
            float pitch = (float) Math.toDegrees(-Math.atan2(direction.y, Math.hypot(direction.x, direction.z)));
            double difference = Math.hypot(MathHelper.wrapDegrees(yaw - orientation.getYaw()),
                    pitch - orientation.getPitch());
            if (difference < best) {
                best = difference;
                selected = candidate;
            }
        }
        return selected;
    }

    public boolean canCompleteReset(Angle current, Angle target) {
        return Math.abs(MathHelper.wrapDegrees(target.getYaw() - current.getYaw())) < 1.0F
                && Math.abs(target.getPitch() - current.getPitch()) < 1.0F;
    }

    // GCDUtil preserves these float-to-double conversions before rounding to a mouse step.
    private float quantise(float delta) {
        double sensitivity = mc.options.getMouseSensitivity().getValue();
        double factor = sensitivity * (double) 0.6F + (double) 0.2F;
        float mouseScale = (float) (factor * factor * factor * 8.0D);
        float gcd = (float) ((double) mouseScale * 0.15D);
        if (gcd <= 1.0E-4F || !Float.isFinite(gcd)) gcd = 0.15F;
        return Math.round(delta / gcd) * gcd;
    }

    // The original URotations.updateRotation applies a second clamp and mouse-step rounding.
    private Angle applyRotation(Angle current, Angle target, float yawSpeed, float pitchSpeed) {
        float yawDelta = MathHelper.wrapDegrees(target.getYaw() - current.getYaw());
        float pitchDelta = target.getPitch() - current.getPitch();
        float yawLimit = Math.min(Math.abs(yawDelta), yawSpeed);
        float pitchLimit = Math.min(Math.abs(pitchDelta), pitchSpeed);
        return new Angle(current.getYaw() + quantise(MathHelper.clamp(yawDelta, -yawLimit, yawLimit)),
                MathHelper.clamp(current.getPitch()
                        + quantise(MathHelper.clamp(pitchDelta, -pitchLimit, pitchLimit)), -90.0F, 90.0F));
    }

    private Vec3d rayVector(float yaw, float pitch) {
        float yawRadians = -yaw * ((float) Math.PI / 180.0F) - (float) Math.PI;
        float pitchRadians = -pitch * ((float) Math.PI / 180.0F);
        float cosYaw = (float) Math.cos(yawRadians);
        float sinYaw = (float) Math.sin(yawRadians);
        float cosPitch = -(float) Math.cos(pitchRadians);
        float sinPitch = (float) Math.sin(pitchRadians);
        return new Vec3d(sinYaw * cosPitch, sinPitch, cosYaw * cosPitch);
    }

    private void resetPhaseCharacteristics() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        phaseTicks = 4 + random.nextInt(7);
        frequencyYaw = 0.15F + random.nextFloat() * 0.35F;
        frequencyPitch = 0.12F + random.nextFloat() * 0.28F;
        microBiasYaw = (random.nextFloat() - 0.5F) * 1.4F;
        microBiasPitch = (random.nextFloat() - 0.5F) * 0.8F;
    }

    @Override
    public void onResetComplete() {
        trackedTarget = null;
        initialized = false;
        smoothedFactor = 0.1F;
        lastYawStep = lastPitchStep = 0.0F;
        phaseTicks = turn180Direction = 0;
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
