package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.BackTrack;
public class ReallyWorldSmoothMode extends AngleSmoothMode {
    public ReallyWorldSmoothMode() { super("ReallyWorld"); }
    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d vector, Entity entity) {
        if (mc.player == null) return current;
        float yawLimit = 360.0F;
        if (entity != null) {
            var box = BackTrack.boundingBox(entity);
            target = AngleUtil.calculateAngle(box.getCenter());
            Vec3d eye = mc.player.getCameraPosVec(mc.getRenderTickCounter().getTickProgress(false));
            Vec3d end = eye.add(mc.player.getRotationVector(current.getPitch(), current.getYaw())
                    .multiply(Aura.getInstance().getAttackDistance()));
            if (box.contains(eye) || box.raycast(eye, end).isPresent()) yawLimit = 0.0F;
        }
        float gcd = ru.recoin.common.util.crystal.AimQuantizer.getStep();
        float deltaYaw = MathHelper.wrapDegrees(target.getYaw() - current.getYaw());
        float deltaPitch = target.getPitch() - current.getPitch();
        float yawStep = ru.recoin.common.util.crystal.AimQuantizer.roundToStep(MathHelper.clamp(deltaYaw, -yawLimit, yawLimit));
        float pitchStep = ru.recoin.common.util.crystal.AimQuantizer.roundToStep(MathHelper.clamp(deltaPitch, -360.0F, 360.0F));
        float pitch = MathHelper.clamp(current.getPitch() + pitchStep, -90.0F, 90.0F);
        return new Angle(current.getYaw() + yawStep - yawStep % gcd, pitch - pitch % gcd);
    }
    @Override
    public Vec3d randomValue() { return Vec3d.ZERO; }
}
