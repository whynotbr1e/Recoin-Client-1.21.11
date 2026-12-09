package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.BackTrack;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RaytracingUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeRotationModel;
import ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeSensitivity;
import ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeReturn;

import java.util.Random;

public final class FunTimeSmoothMode extends AngleSmoothMode {
    private final FunTimeRotationModel model = new FunTimeRotationModel(new Random());
    private ClientPlayerEntity player;
    private ClientWorld world;
    private LivingEntity target;
    private int lastTick = -1;
    private int lastPointTick = -1;
    private int rotationTick = -1;
    private Vec3d aimPoint;
    private FunTimeRotationModel.Motion motion;
    private Angle lastRotation;
    private final FunTimeReturn returnAnimation = new FunTimeReturn();
    private boolean returning;

    public FunTimeSmoothMode() {
        super("FunTime");
    }

    public Vec3d aimPoint(LivingEntity entity, Box box, boolean ignoreWalls) {
        if (mc.player != player || mc.world != world || target != entity || mc.player.age < lastTick
                || mc.player.age - lastTick > 2) {
            reset();
            player = mc.player;
            world = mc.world;
            target = entity;
        }
        if (lastPointTick == player.age && aimPoint != null) return aimPoint;
        lastPointTick = lastTick = player.age;
        Vec3d eye = player.getEyePos();
        Vec3d velocity = player.getVelocity();
        BackTrack backTrack = BackTrack.getInstance();
        Vec3d targetVelocity = backTrack != null && backTrack.box(entity) != null ? Vec3d.ZERO : entity.getVelocity();
        Vec3d relative = targetVelocity.subtract(velocity);
        Vec3d center = box.getCenter().subtract(eye);
        motion = new FunTimeRotationModel.Motion(Math.sqrt(box.squaredMagnitude(eye)), velocity.horizontalLength(),
                player.fallDistance, player.getHandSwingProgress(1.0F), targetVelocity.horizontalLength(), relative.y,
                relative.dotProduct(center.normalize()));
        var point = model.aimPoint(player.age, motion);
        aimPoint = new Vec3d(box.minX + box.getLengthX() * point.x(), box.minY + box.getLengthY() * point.y(),
                box.minZ + box.getLengthZ() * point.z());
        if (!ignoreWalls && !visible(eye, aimPoint, RaycastContext.ShapeType.OUTLINE)) {
            Vec3d fallback = visiblePoint(eye, box);
            if (fallback != null) aimPoint = fallback;
        }
        return aimPoint;
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle requested, Vec3d vector, Entity entity) {
        if (!(entity instanceof LivingEntity living) || mc.player == null || mc.world == null) {
            long now = System.nanoTime();
            if (!returning) {
                returnAnimation.start(now, current.getYaw(), current.getPitch());
                model.reset();
                player = null;
                world = null;
                target = null;
                returning = true;
            }
            var returned = returnAnimation.at(now, requested.getYaw(), requested.getPitch());
            return new Angle(returned.yaw(), returned.pitch());
        }
        Aura aura = Aura.getInstance();
        boolean ignoreWalls = aura.getAttackSetting().isSelected("Ignore The Walls");
        Box box = BackTrack.boundingBox(living);
        Vec3d point = aimPoint(living, box, ignoreWalls);
        if (lastRotation != null && rotationTick == player.age) return lastRotation;
        var config = aura.getConfig();
        var attackHandler = Main.getInstance().getAttackPerpetrator().getAttackHandler();
        boolean inRange = attackHandler.isWithinAttackRange(config);
        boolean ready = inRange && attackHandler.canAttack(config, 0);
        boolean preparing = ready || (inRange && attackHandler.canAttack(config, 4));
        Angle desired = AngleUtil.fromVec3d(point.subtract(player.getEyePos()));
        double distance = Math.max(0.1, box.getCenter().distanceTo(player.getEyePos()));
        float yawRadius = (float) Math.toDegrees(Math.atan2(Math.hypot(box.getLengthX(), box.getLengthZ()) * 0.5, distance));
        float pitchRadius = (float) Math.toDegrees(Math.atan2(box.getLengthY() * 0.5, distance));
        var gaze = model.gaze(player.age, current.getYaw(), current.getPitch(), desired.getYaw(), desired.getPitch(),
                yawRadius, pitchRadius, preparing);
        float gcd = FunTimeSensitivity.step();
        var rotated = model.rotate(player.age, current.getYaw(), current.getPitch(), gaze.yaw(), gaze.pitch(), gcd, motion);
        lastRotation = new Angle(rotated.yaw(), MathHelper.clamp(rotated.pitch(), -90, 90));
        if (ready
                && !RaytracingUtil.rayTrace(lastRotation.toVector(), config.getMaximumRange(), config.getBox(), config.isPartialBlocksOnly())
                && RaytracingUtil.rayTrace(current.toVector(), config.getMaximumRange(), config.getBox(), config.isPartialBlocksOnly())) {
            lastRotation = current;
        }
        rotationTick = player.age;
        return lastRotation;
    }

    public void onAttack(Entity entity) {
        if (entity == target && player != null && player.age == rotationTick) model.onAttack(player.age);
    }

    public void reset() {
        model.reset();
        player = null;
        world = null;
        target = null;
        lastTick = lastPointTick = rotationTick = -1;
        aimPoint = null;
        lastRotation = null;
        returning = false;
        returnAnimation.reset();
    }

    public boolean canCompleteReset() {
        Aura aura = Aura.getInstance();
        if (aura != null && !aura.otvodka.isValue()) return true;
        return returning && returnAnimation.finished(System.nanoTime());
    }

    @Override
    public void onResetComplete() {
        reset();
    }

    @Override
    public boolean snapsSensitivity() {
        return true;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }

    private boolean visible(Vec3d eye, Vec3d point, RaycastContext.ShapeType shape) {
        return mc.world.raycast(new RaycastContext(eye, point, shape, RaycastContext.FluidHandling.NONE, player))
                .getType() == HitResult.Type.MISS;
    }

    private Vec3d visiblePoint(Vec3d eye, Box box) {
        Vec3d center = box.getCenter();
        Vec3d best = null;
        double distance = Double.MAX_VALUE;
        for (double y : new double[]{0.75, 0.55, 0.9, 0.35, 0.15}) {
            for (double x : new double[]{0.5, 0.15, 0.85}) {
                for (double z : new double[]{0.5, 0.15, 0.85}) {
                    Vec3d point = new Vec3d(
                            box.minX + box.getLengthX() * x,
                            box.minY + box.getLengthY() * y,
                            box.minZ + box.getLengthZ() * z
                    );
                    double nextDistance = point.squaredDistanceTo(center);
                    if (nextDistance < distance && visible(eye, point, RaycastContext.ShapeType.COLLIDER)) {
                        best = point;
                        distance = nextDistance;
                    }
                }
            }
            if (best != null) return best;
        }
        return null;
    }

}
