package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.implement.features.modules.combat.BackTrack;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

public final class PidorasSmoothMode extends AngleSmoothMode {
    public static final String NAME = "pidoras";
    private LivingEntity target;
    private Vec3d point;
    private int pointTick = -1;
    private long lastUpdate;
    private double phase;

    public PidorasSmoothMode() {
        super(NAME);
    }

    public Vec3d aimPoint(LivingEntity entity, Box box, boolean ignoreWalls, boolean centerOnly) {
        if (entity != target || mc.player.age < pointTick || mc.player.age - pointTick > 2) {
            point = null;
            target = entity;
            lastUpdate = 0;
        }
        if (point != null && pointTick == mc.player.age) return point;
        pointTick = mc.player.age;
        phase += 0.095;
        Vec3d center = box.getCenter();
        Vec3d floating = new Vec3d(
                center.x + box.getLengthX() * 0.28 * Math.sin(phase),
                center.y + box.getLengthY() * 0.22 * Math.sin(phase * 0.73 + 0.9),
                center.z + box.getLengthZ() * 0.28 * Math.cos(phase * 0.83));
        Vec3d eye = mc.player.getEyePos();
        Vec3d[] candidates = centerOnly ? new Vec3d[]{center} : new Vec3d[]{
                floating, center,
                new Vec3d(center.x, box.minY + box.getLengthY() * 0.8, center.z),
                new Vec3d(center.x, box.minY + box.getLengthY() * 0.3, center.z)
        };
        point = candidates[0];
        for (Vec3d candidate : candidates) {
            if (ignoreWalls || mc.world.raycast(new RaycastContext(eye, candidate,
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player))
                    .getType() == HitResult.Type.MISS) {
                point = candidate;
                break;
            }
        }
        return point;
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle requested, Vec3d vector, Entity entity) {
        long now = System.nanoTime();
        float elapsedTicks = lastUpdate == 0 ? 1.0F
                : MathHelper.clamp((now - lastUpdate) / 50_000_000.0F, 0.0F, 2.0F);
        lastUpdate = now;
        double distance = entity instanceof LivingEntity living && mc.player != null
                ? Math.sqrt(BackTrack.boundingBox(living).squaredMagnitude(mc.player.getEyePos())) : 3.0;
        float proximity = (float) MathHelper.clamp(distance / 3.5, 0.55, 1.0);
        float yawError = MathHelper.wrapDegrees(requested.getYaw() - current.getYaw());
        float pitchError = requested.getPitch() - current.getPitch();
        float blend = 1.0F - (float) Math.exp(-(0.65 + proximity * 0.75) * elapsedTicks);
        float yawStep = MathHelper.clamp(yawError * blend, -110.0F * proximity * elapsedTicks,
                110.0F * proximity * elapsedTicks);
        float pitchStep = MathHelper.clamp(pitchError * blend, -85.0F * proximity * elapsedTicks,
                85.0F * proximity * elapsedTicks);
        return new Angle(current.getYaw() + yawStep,
                MathHelper.clamp(current.getPitch() + pitchStep, -90.0F, 90.0F));
    }

    @Override
    public void onResetComplete() {
        target = null;
        point = null;
        pointTick = -1;
        lastUpdate = 0;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
