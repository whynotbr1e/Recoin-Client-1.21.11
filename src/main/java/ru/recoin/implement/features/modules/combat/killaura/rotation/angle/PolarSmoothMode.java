package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackHandler;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.security.SecureRandom;


public final class PolarSmoothMode extends AngleSmoothMode {
    private final SecureRandom random = new SecureRandom();

    public PolarSmoothMode() { super("Polar"); }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d direction, Entity entity) {
        AttackHandler handler = Main.getInstance().getAttackPerpetrator().getAttackHandler();
        StopWatch timer = handler.getAttackTimer();
        int hitCounter = handler.getCount();
        float factor = random.nextBoolean() ? 0.4F : 0.2F;
        Angle delta = AngleUtil.calculateDelta(current, target);
        float yaw = delta.getYaw();
        float pitch = delta.getPitch();
        float hypot = (float)Math.hypot(Math.abs(yaw), Math.abs(pitch));
        if (hypot < 1.0E-5F) return target;
        float yawLimit = Math.abs(yaw / hypot) * 180.0F;
        float pitchLimit = Math.abs(pitch / hypot) * 180.0F;
        float clampedYaw = MathHelper.clamp(yaw, -yawLimit, yawLimit);
        float clampedPitch = MathHelper.clamp(pitch, -pitchLimit, pitchLimit);

        Aura aura = Aura.getInstance();
        if (aura != null && aura.getTarget() != null && aura.isPolarCritReady()
                && (entity == null || aura.getTarget() == entity && handler.isWithinAttackRange(aura.getConfig()))) {
            return new Angle(current.getYaw() + clampedYaw, current.getPitch() + clampedPitch);
        }

        float lerp = !timer.finished(500L) ? -0.2F : factor;
        float timeYaw = (System.currentTimeMillis() % 2000L) / 75.0F;
        float timePitch = (System.currentTimeMillis() % 1000L) / 75.0F;
        Angle wave = switch (hitCounter % 4) {
            case 0 -> new Angle((float)Math.cos(timeYaw), (float)Math.sin(timePitch));
            case 1 -> new Angle((float)Math.sin(timeYaw), (float)Math.cos(timePitch));
            case 2 -> new Angle((float)Math.sin(timeYaw), (float)-Math.cos(timePitch));
            default -> new Angle((float)-Math.cos(timeYaw), (float)Math.sin(timePitch));
        };
        float amountYaw = Math.clamp(randomLerp(lerp, lerp + 0.2F), 0.0F, 1.0F);
        float amountPitch = Math.clamp(randomLerp(lerp, lerp + 0.2F), 0.0F, 1.0F);
        float noiseYaw = !timer.finished(1000L) ? randomLerp(6.0F, 12.0F) * wave.getYaw() : 0.0F;
        float noisePitch = !timer.finished(1000L) ? randomLerp(2.0F, 4.0F) * wave.getPitch() : 0.0F;
        return new Angle(
                MathHelper.lerp(amountYaw, current.getYaw(), current.getYaw() + clampedYaw) + noiseYaw,
                MathHelper.lerp(amountPitch, current.getPitch(), current.getPitch() + clampedPitch) + noisePitch);
    }

    @Override public Vec3d randomValue() { return Vec3d.ZERO; }
    private float randomLerp(float min, float max) { return MathHelper.lerp(random.nextFloat(), min, max); }
}
