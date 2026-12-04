package ru.recoin.implement.features.modules.misc.serverhelper;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;

public final class DonationPotionSmoothMode extends AngleSmoothMode {
    public DonationPotionSmoothMode() {
        super("DonationPotion");
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
        if (target == null) return current;
        float speed = 25.0F + (float) Math.random() * 10.0F;
        float yawDelta = MathHelper.wrapDegrees(target.getYaw() - current.getYaw());
        float pitchDelta = target.getPitch() - current.getPitch();
        return new Angle(current.getYaw() + MathHelper.clamp(yawDelta, -speed, speed),
                MathHelper.clamp(current.getPitch() + MathHelper.clamp(pitchDelta, -speed, speed), -90.0F, 90.0F));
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
