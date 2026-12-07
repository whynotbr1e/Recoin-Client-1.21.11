package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.MaceHelper;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

import java.security.SecureRandom;
import java.util.concurrent.ThreadLocalRandom;

/** Velocity-coupled randomized aim rotation mode with quantized mouse steps. */
public final class TestSmoothMode extends AngleSmoothMode {
    public static final String NAME = "test";

    private LivingEntity lastTarget;
    private Object lastWorld;
    private float snapTimer;
    private float lockedYaw;
    private float lockedPitch;
    private long postAttackLockStartMs;
    private long postAttackLockDurationMs;
    private float yawVelocity;
    private float pitchVelocity;
    private float maxSpeed;
    private float speedRampAngle;
    private float acceleration;
    private float pitchCoupling;
    private float deadzone;
    private long lastParamsUpdateMs;
    private long paramsIntervalMs;
    private long targetStartTimeMs;
    private long onTargetStartTimeMs;
    private float slowdownFactor;
    private float aimHeightRatio;
    private float aimOffsetX;
    private float aimOffsetZ;

    public TestSmoothMode() {
        super(NAME);
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        if (mc.player == null || mc.world == null || !(entity instanceof LivingEntity target)) {
            reset();
            if (targetAngle == null) return currentAngle;
            float yawDiff = MathHelper.wrapDegrees(targetAngle.getYaw() - currentAngle.getYaw());
            float pitchDiff = targetAngle.getPitch() - currentAngle.getPitch();
            if (Math.hypot(yawDiff, pitchDiff) < 1.0F) return targetAngle;
            return stepQuantized(currentAngle.getYaw(), currentAngle.getPitch(),
                    targetAngle.getYaw(), targetAngle.getPitch(), 25.0F, 25.0F);
        }

        if (lastTarget != target || lastWorld != mc.world) {
            reset();
            lastTarget = target;
            lastWorld = mc.world;
        }

        long now = System.currentTimeMillis();
        MaceHelper maceHelper = MaceHelper.getInstance();
        boolean maceMode = isMaceAirborne() || (maceHelper != null && maceHelper.isWindSmashActive() && !mc.player.isOnGround());
        float attackRange = effectiveAttackRange(target);

        if (targetStartTimeMs == 0L) targetStartTimeMs = now;
        if (aimHeightRatio == 0.0F) aimHeightRatio = randomUniform(0.34F, 0.65F);

        if (now - lastParamsUpdateMs > paramsIntervalMs) {
            lastParamsUpdateMs = now;
            paramsIntervalMs = (long) randomUniform(25.0F, 50.0F);
            maxSpeed = randomUniform(142.0F, 200.0F);
            speedRampAngle = randomUniform(34.0F, 54.0F);
            acceleration = randomUniform(7.0F, 14.0F);
            pitchCoupling = randomUniform(0.04F, 0.12F) * (ThreadLocalRandom.current().nextBoolean() ? 1.0F : -1.0F);
            deadzone = randomUniform(0.4F, 0.9F);
        }

        boolean maceHigh = maceMode && (target.getY() >= mc.player.getY() - 0.3D || target.getY() - target.lastY > 0.05D);
        double heightRatio = maceMode ? (maceHigh ? 0.25D : 0.9D) : aimHeightRatio;
        Vec3d cameraPos = mc.player.getCameraPosVec(mc.getRenderTickCounter().getTickProgress(false));
        Vec3d aimVec = aimPoint(target, heightRatio, maceMode ? 0.0D : aimOffsetX, 0.0D, maceMode ? 0.0D : aimOffsetZ)
                .subtract(cameraPos).normalize();
        float targetYaw = (float) Math.toDegrees(Math.atan2(-aimVec.x, aimVec.z));
        float targetPitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(aimVec.y, Math.hypot(aimVec.x, aimVec.z))), -90.0D, 90.0D);

        float currentYaw = currentAngle.getYaw();
        float currentPitch = currentAngle.getPitch();

        boolean postAttackSnap = false;
        if (snapTimer > randomSecure(0.43F, 0.75F)) {
            postAttackSnap = true;
            snapTimer = randomSecure(0.13F, 0.25F);
        }

        if (postAttackSnap) {
            lockedYaw = targetYaw;
            lockedPitch = targetPitch;
        } else if (now - postAttackLockStartMs < postAttackLockDurationMs
                && intersectsBox(mc.player.getEyePos(), lockedYaw, lockedPitch, target.getBoundingBox(), attackRange)) {
            targetYaw = lockedYaw;
            targetPitch = lockedPitch;
        }

        boolean onTarget = intersectsBox(mc.player.getEyePos(), currentYaw, currentPitch, target.getBoundingBox(), attackRange);
        if (onTarget) {
            if (onTargetStartTimeMs == 0L) onTargetStartTimeMs = now;
        } else {
            onTargetStartTimeMs = 0L;
        }

        float rawSlowdown = MathHelper.clamp(((float) (onTargetStartTimeMs == 0L ? 0L : now - onTargetStartTimeMs) - 250.0F) / 300.0F, 0.0F, 1.0F);
        if (rawSlowdown >= slowdownFactor) {
            slowdownFactor = rawSlowdown;
        } else {
            slowdownFactor += (rawSlowdown - slowdownFactor) * 4.0F;
        }

        float yawDelta = MathHelper.wrapDegrees(targetYaw - currentYaw);
        float pitchDelta = targetPitch - currentPitch;
        float totalDelta = (float) Math.hypot(yawDelta, pitchDelta);

        float desiredSpeed = maxSpeed
                * MathHelper.clamp(totalDelta / speedRampAngle, 0.0F, 1.0F)
                * MathHelper.lerp(MathHelper.clamp((float) (now - targetStartTimeMs) / 220.0F, 0.0F, 1.0F), 0.78F, 1.0F)
                * (1.0F - MathHelper.clamp(slowdownFactor, 0.0F, 1.0F) * (maceMode ? 0.35F : 1.0F))
                * (postAttackSnap ? 1.25F : 1.0F)
                * (maceHigh ? 2.2F : (maceMode ? 1.8F : 1.0F))
                * (mc.player.handSwingTicks > randomSecure(0.2F, 0.4F) && !maceMode ? 0.5F : 1.0F);

        float accel = acceleration * (postAttackSnap ? 4.0F : 1.0F) * (maceHigh ? 2.0F : (maceMode ? 1.5F : 1.0F));
        float intersectDamp = mc.player.getBoundingBox().intersects(target.getBoundingBox()) ? 2.0F : 1.0F;
        float dirYaw = totalDelta < 0.001F ? 0.0F : yawDelta / totalDelta;
        float dirPitch = totalDelta < 0.001F ? 0.0F : pitchDelta / totalDelta;

        float yawAccelLimit = accel * (maceMode ? 0.6F : 1.2F);
        yawVelocity += MathHelper.clamp(desiredSpeed * dirYaw * 1.25F / intersectDamp - yawVelocity, -yawAccelLimit, yawAccelLimit);
        pitchVelocity += MathHelper.clamp(desiredSpeed * dirPitch + yawVelocity * pitchCoupling - pitchVelocity, -accel * 0.68F, accel * 0.68F);
        yawVelocity = MathHelper.clamp(yawVelocity, -Math.abs(yawDelta), Math.abs(yawDelta));
        pitchVelocity = MathHelper.clamp(pitchVelocity,
                -Math.abs(pitchDelta) - Math.abs(yawVelocity * pitchCoupling),
                Math.abs(pitchDelta) + Math.abs(yawVelocity * pitchCoupling));

        if (totalDelta < deadzone && onTarget) {
            yawVelocity = pitchVelocity = 0.0F;
        }

        float maxYawStep = Math.min(Math.abs(yawVelocity),
                cappedYawSpeed(targetYaw, currentYaw, maceMode ? 0.8F : 1.0F, maceMode ? 1.2F : 1.5F))
                * (maceHigh ? 2.2F : (maceMode ? 1.9F : 1.0F));
        float maxPitchStep = Math.min(Math.abs(pitchVelocity),
                cappedPitchSpeed(targetPitch, currentPitch, maceHigh ? 1.0F : (maceMode ? 1.5F : 2.5F), maceHigh ? 1.8F : (maceMode ? 2.5F : 4.0F)))
                * (maceHigh ? 2.4F : (maceMode ? 1.9F : 1.0F));
        if (maceMode && !maceHigh) {
            maxYawStep *= 2.0F;
            maxPitchStep *= 2.0F;
        }

        return stepQuantized(currentYaw, currentPitch, targetYaw, targetPitch, maxYawStep, maxPitchStep);
    }

    public void onAttack() {
        snapTimer = randomSecure(1.9F, 2.3F);
        postAttackLockStartMs = System.currentTimeMillis();
        postAttackLockDurationMs = (long) ThreadLocalRandom.current().nextDouble(180.0D, 240.0D);
        aimHeightRatio = randomUniform(0.54F, 0.72F);
        aimOffsetX = randomUniform(-0.12F, 0.12F);
        aimOffsetZ = randomUniform(-0.12F, 0.12F);
    }

    public void reset() {
        lastTarget = null;
        lastWorld = null;
        snapTimer = 0.0F;
        lockedYaw = lockedPitch = 0.0F;
        postAttackLockStartMs = postAttackLockDurationMs = 0L;
        yawVelocity = pitchVelocity = 0.0F;
        lastParamsUpdateMs = paramsIntervalMs = 0L;
        targetStartTimeMs = 0L;
        onTargetStartTimeMs = 0L;
        slowdownFactor = 0.0F;
        aimHeightRatio = 0.0F;
        aimOffsetX = aimOffsetZ = 0.0F;
    }

    @Override
    public boolean snapsSensitivity() {
        return true;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }

    private static boolean isMaceAirborne() {
        return mc.player != null && mc.player.getMainHandStack().isOf(Items.MACE) && !mc.player.isOnGround();
    }

    private static float effectiveAttackRange(LivingEntity target) {
        Aura aura = Aura.getInstance();
        double range = aura != null ? aura.getAttackDistance() : 3.0D;
        if (mc.player != null && target != null && mc.player.isGliding() && target.isGliding()) {
            range = Math.max(range, 5.0D);
        }
        return (float) range;
    }

    private static Vec3d aimPoint(LivingEntity target, double heightRatio, double offsetX, double offsetY, double offsetZ) {
        return target.getEntityPos().add(offsetX,
                MathHelper.clamp(target.getHeight() * heightRatio + offsetY, 0.1D, Math.max(0.1D, target.getHeight() - 0.1D)),
                offsetZ);
    }

    private static boolean intersectsBox(Vec3d eye, float yaw, float pitch, Box box, double range) {
        if (range <= 0.0D) return false;
        Vec3d dir = lookVector(yaw, pitch);
        double tMin = 0.0D;
        double tMax = range;
        for (int axis = 0; axis < 3; axis++) {
            double d = axis == 0 ? dir.x : (axis == 1 ? dir.y : dir.z);
            double o = axis == 0 ? eye.x : (axis == 1 ? eye.y : eye.z);
            double min = axis == 0 ? box.minX : (axis == 1 ? box.minY : box.minZ);
            double max = axis == 0 ? box.maxX : (axis == 1 ? box.maxY : box.maxZ);
            if (Math.abs(d) < 1.0E-9D) {
                if (o < min || o > max) return false;
            } else {
                double inv = 1.0D / d;
                double t1 = (min - o) * inv;
                double t2 = (max - o) * inv;
                if (t1 > t2) {
                    double tmp = t1;
                    t1 = t2;
                    t2 = tmp;
                }
                tMin = Math.max(tMin, t1);
                tMax = Math.min(tMax, t2);
                if (tMin > tMax) return false;
            }
        }
        return tMax >= 0.0D && tMin <= range;
    }

    private static Vec3d lookVector(float yaw, float pitch) {
        float pitchRad = pitch * (float) (Math.PI / 180.0D);
        float yawRad = -yaw * (float) (Math.PI / 180.0D);
        float cosYaw = MathHelper.cos(yawRad);
        float sinYaw = MathHelper.sin(yawRad);
        float cosPitch = MathHelper.cos(pitchRad);
        float sinPitch = MathHelper.sin(pitchRad);
        return new Vec3d(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
    }

    private static float cappedYawSpeed(float targetYaw, float currentYaw, float minDiv, float maxDiv) {
        return mc.player == null
                ? 360.0F
                : Math.max(gcdStep(), Math.abs(MathHelper.wrapDegrees(targetYaw - currentYaw)) / Math.max(1.0F, randomUniform(minDiv, maxDiv)));
    }

    private static float cappedPitchSpeed(float targetPitch, float currentPitch, float minDiv, float maxDiv) {
        return mc.player == null
                ? 360.0F
                : Math.max(gcdStep(), Math.abs(targetPitch - currentPitch) / Math.max(1.0F, randomUniform(minDiv, maxDiv)));
    }

    private static Angle stepQuantized(float currentYaw, float currentPitch, float targetYaw, float targetPitch,
                                       float maxYawStep, float maxPitchStep) {
        float yawDiff = MathHelper.wrapDegrees(targetYaw - currentYaw);
        float pitchDiff = targetPitch - currentPitch;
        float yawLimit = Math.min(Math.abs(yawDiff), maxYawStep);
        float pitchLimit = Math.min(Math.abs(pitchDiff), maxPitchStep);
        float yawStep = quantizeDelta(MathHelper.clamp(yawDiff, -yawLimit, yawLimit));
        float pitchStep = quantizeDelta(MathHelper.clamp(pitchDiff, -pitchLimit, pitchLimit));
        return new Angle(currentYaw + yawStep, MathHelper.clamp(currentPitch + pitchStep, -90.0F, 90.0F));
    }

    private static float quantizeDelta(float delta) {
        float gcd = gcdStep();
        return gcd <= 0.0F ? delta : Math.round(delta / gcd) * gcd;
    }

    private static float gcdStep() {
        double sensitivity = 0.5D;
        if (mc != null && mc.options != null) {
            try {
                sensitivity = mc.options.getMouseSensitivity().getValue();
            } catch (Throwable ignored) {
            }
        }
        double scaled = sensitivity * 0.6F + 0.2F;
        float cubic = (float) (scaled * scaled * scaled * 8.0D);
        return (float) (cubic * 0.15D);
    }

    private static float randomUniform(float min, float max) {
        return min + ThreadLocalRandom.current().nextFloat() * (max - min);
    }

    private static float randomSecure(float min, float max) {
        float t = MathHelper.clamp(new SecureRandom().nextFloat(), 0.0F, 1.0F);
        return max + t * (min - max);
    }
}
