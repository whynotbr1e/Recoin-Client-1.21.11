package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.BackTrack;

import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.Deque;


public final class RakeDolboebSmoothMode extends AngleSmoothMode {
    private static final int POINT_HISTORY = 6;
    private static final double MIN_POINT_GAP = 0.32;
    private static final int SPEED_HISTORY = 8;
    private static final float MIN_SPEED_GAP = 0.035F;

    private final SecureRandom random = new SecureRandom();
    private final Deque<double[]> recentPoints = new ArrayDeque<>();
    private final Deque<Float> recentSpeeds = new ArrayDeque<>();

    private Entity lastEntity;
    private boolean locked;
    private double[] point = {0.5, 0.6, 0.5};

    private float baseSpeed, speedWobble, wobbleFreq, wobblePhase;
    private float curveAmount, curveSign, maxStep, minStep, predictTicks;
    private int tick;

    public RakeDolboebSmoothMode() {
        super("RAKEDOLBOEB");
        rollTransition();
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        if (entity == null || mc.player == null) {
            locked = false;
            return step(currentAngle, targetAngle);
        }
        if (entity != lastEntity) {
            lastEntity = entity;
            locked = false;
            pickNewPoint();
            rollTransition();
        }

        Box box = BackTrack.boundingBox(entity);
        boolean onTarget = crosshairOn(currentAngle, box);

        if (locked) {
            if (onTarget) return currentAngle;
            locked = false;
            pickNewPoint();
            rollTransition();
        }

        Angle aim = AngleUtil.calculateAngle(predictedPoint(entity, box));
        Angle delta = AngleUtil.calculateDelta(currentAngle, aim);
        float dist = (float) Math.hypot(delta.getYaw(), delta.getPitch());

        if (onTarget && dist < 1.6F + random.nextFloat() * 1.4F) {
            locked = true;
            return currentAngle;
        }
        return step(currentAngle, aim);
    }

    private Angle step(Angle current, Angle aim) {
        tick++;
        Angle delta = AngleUtil.calculateDelta(current, aim);
        float dy = delta.getYaw(), dp = delta.getPitch();
        float dist = (float) Math.hypot(dy, dp);
        if (dist < 1.0E-3F) return current;


        float wobble = (float) Math.sin(tick * wobbleFreq + wobblePhase) * speedWobble;
        float factor = MathHelper.clamp(baseSpeed + wobble + (random.nextFloat() - 0.5F) * 0.08F, 0.08F, 0.75F);
        float len = MathHelper.clamp(dist * factor, Math.min(minStep, dist), maxStep);

        float ux = dy / dist, uy = dp / dist;

        float fade = MathHelper.clamp(dist / 25F, 0.25F, 1F);
        float bleed = len * curveAmount * curveSign * fade + len * (random.nextFloat() - 0.5F) * 0.12F;
        float moveYaw = ux * len - uy * bleed;
        float movePitch = uy * len + ux * bleed;


        float minCross = len * (0.06F + random.nextFloat() * 0.07F);
        if (Math.abs(movePitch) < minCross) movePitch = Math.copySign(minCross, movePitch == 0 ? curveSign : movePitch);
        if (Math.abs(moveYaw) < minCross) moveYaw = Math.copySign(minCross, moveYaw == 0 ? -curveSign : moveYaw);
        float pitchLimit = 4F + random.nextFloat() * 4F;
        movePitch = MathHelper.clamp(movePitch, -pitchLimit, pitchLimit);

        float pitch = MathHelper.clamp(current.getPitch() + movePitch, -90F, 90F);
        return new Angle(current.getYaw() + moveYaw, pitch);
    }

    private boolean crosshairOn(Angle angle, Box box) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(angle.toVector().multiply(8.0));
        return box.contains(eye) || box.raycast(eye, end).isPresent();
    }

    private Vec3d predictedPoint(Entity entity, Box box) {
        Vec3d vel = new Vec3d(entity.getX() - entity.lastX, entity.getY() - entity.lastY, entity.getZ() - entity.lastZ);
        Vec3d base = new Vec3d(
                MathHelper.lerp(point[0], box.minX, box.maxX),
                MathHelper.lerp(point[1], box.minY, box.maxY),
                MathHelper.lerp(point[2], box.minZ, box.maxZ));
        return base.add(vel.x * predictTicks, vel.y * predictTicks * 0.5, vel.z * predictTicks);
    }

    private void pickNewPoint() {
        double[] candidate = null;
        for (int attempt = 0; attempt < 40; attempt++) {
            double[] c = {
                    0.15 + random.nextDouble() * 0.7,
                    0.2 + random.nextDouble() * 0.68,
                    0.15 + random.nextDouble() * 0.7
            };
            if (farFromRecent(c)) {
                candidate = c;
                break;
            }
            candidate = c;
        }
        point = candidate;
        recentPoints.addLast(point);
        if (recentPoints.size() > POINT_HISTORY) recentPoints.removeFirst();
    }

    private boolean farFromRecent(double[] c) {
        for (double[] p : recentPoints) {
            double dx = c[0] - p[0], dy = (c[1] - p[1]) * 1.4, dz = c[2] - p[2];
            if (Math.sqrt(dx * dx + dy * dy + dz * dz) < MIN_POINT_GAP) return false;
        }
        return true;
    }

    private void rollTransition() {
        float speed = 0.22F;
        for (int attempt = 0; attempt < 30; attempt++) {
            speed = 0.55F + random.nextFloat() * 0.15F;
            if (farFromRecentSpeeds(speed)) break;
        }
        baseSpeed = speed;
        recentSpeeds.addLast(speed);
        if (recentSpeeds.size() > SPEED_HISTORY) recentSpeeds.removeFirst();

        speedWobble = 0.03F + random.nextFloat() * 0.1F;
        wobbleFreq = 0.35F + random.nextFloat() * 0.9F;
        wobblePhase = random.nextFloat() * (float) (Math.PI * 2);
        curveAmount = 0.12F + random.nextFloat() * 0.28F;
        curveSign = random.nextBoolean() ? 1F : -1F;
        maxStep = 30F + random.nextFloat() * 15F;
        minStep = 0.9F + random.nextFloat() * 1.6F;
        predictTicks = 1.2F + random.nextFloat() * 2.6F;
    }

    private boolean farFromRecentSpeeds(float speed) {
        for (float s : recentSpeeds) {
            if (Math.abs(s - speed) < MIN_SPEED_GAP) return false;
        }
        return true;
    }

    @Override
    public void onResetComplete() {
        locked = false;
        lastEntity = null;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
