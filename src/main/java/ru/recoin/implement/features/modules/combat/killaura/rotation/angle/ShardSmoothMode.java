package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.features.modules.combat.BackTrack;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.PointFinder;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

import java.util.concurrent.ThreadLocalRandom;

public final class ShardSmoothMode extends AngleSmoothMode {
    private final ShardMotion motion = new ShardMotion(ThreadLocalRandom.current());
    private LivingEntity tracked;
    private LivingEntity armed;
    private Vec3d localPoint;
    private boolean approaching, returning;
    private int approachAge;

    public ShardSmoothMode() {
        super("Shard");
    }

    public void reset() {
        armed = null;
        tracked = null;
        approaching = returning = false;
        localPoint = null;
        motion.reset();
    }

    public int leadTicks() {
        return motion.leadTicks();
    }

    public boolean beginTick(LivingEntity target, int ticksToHit) {
        armed = null;
        boolean changed = target != tracked;
        tracked = target;
        if (target == null) {
            motion.observeTarget(Double.NaN, Double.NaN, true);
        } else {
            Vec3d delta = BackTrack.boundingBox(target).getCenter().subtract(mc.player.getEyePos());
            Angle bearing = AngleUtil.fromVec3d(delta);
            motion.observeTarget(delta.horizontalLengthSquared() < 1e-8 ? Double.NaN : bearing.getYaw(),
                    bearing.getPitch(), changed);
        }
        if (approaching && (changed || ticksToHit < 0 || approachAge >= 18)) startReturn();
        if (approaching) return true;
        if (!motion.beginTick(changed, returning ? -1 : ticksToHit)) return false;
        motion.startStroke(false);
        approachAge = 0;
        approaching = true;
        return true;
    }

    private void startReturn() {
        approaching = false;
        returning = true;
        localPoint = null;
        motion.startStroke(true);
    }

    public void onAttack() {
        armed = null;
        motion.afterHit();
        startReturn();
    }

    public boolean armedFor(LivingEntity target) {
        return armed != null && armed == target;
    }

    public Angle idle(LivingEntity target) {
        armed = null;
        if (target == null) beginTick(null, -1);
        Angle rotation = RotationController.INSTANCE.getRotation();
        float current = rotation.getYaw();
        float camera = mc.player.getYaw();
        float desired = camera;
        if (target != null) {
            Vec3d delta = BackTrack.boundingBox(target).getCenter().subtract(mc.player.getEyePos());
            desired = delta.horizontalLengthSquared() < 1e-8 ? current : AngleUtil.fromVec3d(delta).getYaw();
        }
        float yaw = motion.follow(current, desired, target != null);
        float pitch = motion.idlePitch(rotation.getPitch(), yaw - current, camera, returning);
        if (returning) {
            double fraction = motion.strokeFraction(0, pitch - rotation.getPitch(), MathUtil.computeGcd());
            pitch = (float) (rotation.getPitch() + (pitch - rotation.getPitch()) * fraction);
            returning = fraction < 1;
        }
        return new Angle(yaw, pitch);
    }

    public Angle snap(LivingEntity target, Box box, float range, PointFinder finder,
                      boolean ignoreWalls, boolean partialOnly, boolean readyNow) {
        approachAge++;
        Vec3d eye = mc.player.getEyePos();
        Angle current = RotationController.INSTANCE.getRotation();
        Angle end = null;
        if (localPoint != null) {
            Vec3d point = box.getCenter().add(localPoint.x * box.getLengthX(),
                    localPoint.y * box.getLengthY(), localPoint.z * box.getLengthZ());
            end = checkedSnap(eye, point, box, range, finder, ignoreWalls, partialOnly);
        }
        if (end == null) end = chooseEndpoint(target, box, range, finder, ignoreWalls, partialOnly, eye);
        if (end == null) {
            startReturn();
            return null;
        }
        float dx = MathHelper.wrapDegrees(end.getYaw() - current.getYaw());
        float dy = end.getPitch() - current.getPitch();
        double fraction = motion.strokeFraction(dx, dy, MathUtil.computeGcd());
        // A rounded intermediate step can already intersect the box. Conversely,
        // reaching the endpoint early must not cancel the pending attack.
        Angle next = fraction >= 1 ? end : new Angle((float) (current.getYaw() + dx * fraction),
                (float) (current.getPitch() + dy * fraction)).adjustSensitivity();
        if (readyNow && (fraction >= 1 || hitsTarget(eye, next, box, range, finder, ignoreWalls, partialOnly))) {
            armed = target;
        }
        return next;
    }

    private Angle chooseEndpoint(LivingEntity target, Box box, float range, PointFinder finder,
                                 boolean ignoreWalls, boolean partialOnly, Vec3d eye) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Vec3d center = box.getCenter();
        for (int attempt = 0; attempt < 12; attempt++) {
            double azimuth = random.nextDouble(2 * Math.PI);
            double radius = Math.sqrt(random.nextDouble()) * 0.48;
            double x = center.x + Math.cos(azimuth) * radius * box.getLengthX();
            double z = center.z + Math.sin(azimuth) * radius * box.getLengthZ();
            double horizontal = Math.hypot(x - eye.x, z - eye.z);
            if (horizontal < 1e-6 || horizontal > range) continue;

            // Choose a point inside the reachable vertical slice.
            double reach = Math.sqrt((double) range * range - horizontal * horizontal);
            double low = Math.max(box.minY - eye.y, -reach);
            double high = Math.min(box.maxY - eye.y, reach);
            if (low > high) continue;
            double minStep = -Math.atan2(high, horizontal);
            double maxStep = -Math.atan2(low, horizontal);
            double step = minStep + (maxStep - minStep) * motion.sampleArc();
            Vec3d point = new Vec3d(x, eye.y - horizontal * Math.tan(step), z);
            Angle snap = checkedSnap(eye, point, box, range, finder, ignoreWalls, partialOnly);
            if (snap != null) {
                localPoint = new Vec3d((point.x - center.x) / box.getLengthX(),
                        (point.y - center.y) / box.getLengthY(), (point.z - center.z) / box.getLengthZ());
                return snap;
            }
        }

        // A narrow exposed edge can be missed by all random samples.
        Vec3d nearest = new Vec3d(Math.clamp(eye.x, box.minX, box.maxX),
                Math.clamp(eye.y, box.minY, box.maxY), Math.clamp(eye.z, box.minZ, box.maxZ));
        Angle snap = checkedSnap(eye, nearest, box, range, finder, ignoreWalls, partialOnly);
        if (snap == null) {
            var points = finder.generateMultiPointCandidatePoints(target, range, ignoreWalls, partialOnly).getLeft();
            int start = points.isEmpty() ? 0 : random.nextInt(points.size());
            for (int i = 0; i < points.size() && snap == null; i++) {
                Vec3d point = points.get((start + i) % points.size());
                snap = checkedSnap(eye, point, box, range, finder, ignoreWalls, partialOnly);
            }
        }
        return snap;
    }

    private Angle checkedSnap(Vec3d eye, Vec3d point, Box box, float range, PointFinder finder,
                              boolean ignoreWalls, boolean partialOnly) {
        Angle angle = AngleUtil.fromVec3d(point.subtract(eye)).adjustSensitivity();
        return hitsTarget(eye, angle, box, range, finder, ignoreWalls, partialOnly) ? angle : null;
    }

    private boolean hitsTarget(Vec3d eye, Angle angle, Box box, float range, PointFinder finder,
                               boolean ignoreWalls, boolean partialOnly) {
        if (box.contains(eye)) return true;
        Vec3d hit = box.raycast(eye, eye.add(angle.toVector().multiply(range))).orElse(null);
        return hit != null && finder.isValidPoint(eye, hit, range, ignoreWalls, partialOnly);
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle requested, Vec3d vector, Entity entity) {
        // Approach steps and the final ray are already quantized.
        Angle adjusted = entity != null ? requested : requested.adjustSensitivity();
        // Reset plans pass no vector and may return to any camera pitch.
        if (entity == null && vector != null && !returning && !motion.flipping()) {
            adjusted.setPitch(motion.varyPitch(adjusted.getPitch(), MathUtil.computeGcd()));
        }
        motion.recordStep(adjusted.getYaw() - current.getYaw(), adjusted.getPitch() - current.getPitch());
        return adjusted;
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
