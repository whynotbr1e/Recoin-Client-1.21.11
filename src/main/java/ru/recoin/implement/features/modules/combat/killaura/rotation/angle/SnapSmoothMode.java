package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

public class SnapSmoothMode extends AngleSmoothMode {
    public SnapSmoothMode() {
        this("Snap");
    }

    protected SnapSmoothMode(String name) {
        super(name);
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d vec, Entity entity) {
        if (target == null) return current;
        if (current == null) current = AngleUtil.cameraAngle();

        float camYaw = mc.player != null ? mc.player.getYaw() : current.getYaw();
        float targetYaw = camYaw + MathHelper.wrapDegrees(target.getYaw() - camYaw);
        float targetPitch = MathHelper.clamp(target.getPitch(), -90.0F, 90.0F);

        float yawDelta = targetYaw - current.getYaw();
        float pitchDelta = targetPitch - current.getPitch();
        float diff = (float) Math.hypot(yawDelta, pitchDelta);
        if (diff < 1.0E-4F) return current;

        float speed = entity != null ? 1.0F : 0.4F;
        float lineYaw = Math.abs(yawDelta / diff) * 180.0F;
        float linePitch = Math.abs(pitchDelta / diff) * 180.0F;

        float factor = MathHelper.clamp(MathUtil.getRandom(speed, speed + 0.15F), 0.0F, 1.0F);
        double gcd = MathUtil.computeGcd();

        float moveYaw = MathHelper.clamp(yawDelta, -lineYaw, lineYaw) * factor;
        float movePitch = MathHelper.clamp(pitchDelta, -linePitch, linePitch) * factor;

        float yaw = (float) (current.getYaw() + Math.round(moveYaw / gcd) * gcd);
        float pitch = MathHelper.clamp((float) (current.getPitch() + Math.round(movePitch / gcd) * gcd), -90.0F, 90.0F);

        return new Angle(yaw, pitch) {
            @Override
            public Angle adjustSensitivity() {
                return this;
            }
        };
    }

    @Override
    public Vec3d randomValue() {
        return new Vec3d(0.12F, 0.12F, 0.12F);
    }
}
