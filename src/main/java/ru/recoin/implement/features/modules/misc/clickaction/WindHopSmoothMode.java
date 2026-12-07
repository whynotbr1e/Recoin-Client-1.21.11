package ru.recoin.implement.features.modules.misc.clickaction;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;

import java.util.concurrent.ThreadLocalRandom;

public final class WindHopSmoothMode extends AngleSmoothMode {
    private final float maxSpeed;
    private final float response;
    private final float acceleration;
    private float speed;

    public WindHopSmoothMode() {
        super("WindHop");
        var random = ThreadLocalRandom.current();
        maxSpeed = random.nextFloat(38.0F, 68.0F);
        response = random.nextFloat(0.48F, 0.70F);
        acceleration = random.nextFloat(14.0F, 24.0F);
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
        float yaw = MathHelper.wrapDegrees(target.getYaw() - current.getYaw());
        float pitch = target.getPitch() - current.getPitch();
        float distance = (float) Math.hypot(yaw, pitch);
        if (distance < 0.001F) {
            speed = 0.0F;
            return target;
        }
        var random = ThreadLocalRandom.current();
        float desired = Math.min(maxSpeed, distance * (response + random.nextFloat() * 0.14F) + 1.2F);
        speed = Math.min(distance, Math.min(desired, speed * random.nextFloat(1.45F, 1.8F) + acceleration));
        float factor = speed / distance;
        return new Angle(current.getYaw() + yaw * factor, current.getPitch() + pitch * factor);
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
