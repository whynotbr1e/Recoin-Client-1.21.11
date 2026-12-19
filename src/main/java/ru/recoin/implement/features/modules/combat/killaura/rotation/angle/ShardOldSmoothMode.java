package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

import java.util.concurrent.ThreadLocalRandom;

public final class ShardOldSmoothMode extends AngleSmoothMode {
    public static final String MODE = "Shard Old";

    private int sweepLength;
    private int sweepStep;
    private int direction = 1;
    private float startPitch;
    private float endPitch;
    private boolean attackLikely;

    public void setAttackLikely(boolean ready) {
        attackLikely = ready;
    }

    public ShardOldSmoothMode() {
        super(MODE);
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }

    @Override
    public boolean snapsSensitivity() {
        return true;
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle aim, Vec3d point, Entity entity) {
        if (aim == null) return current;
        if (entity == null || mc.player == null) return aim;
        ThreadLocalRandom rand = ThreadLocalRandom.current();
        if (attackLikely) {
            return new Angle(
                    MathHelper.wrapDegrees(aim.getYaw()) + rand.nextFloat(-0.74F, 0.74F),
                    MathHelper.clamp(aim.getPitch() + rand.nextFloat(-0.54F, 0.54F), -90.0F, 90.0F));
        }

        return nextSweepAngle(current, rand);
    }

    private Angle nextSweepAngle(Angle current, ThreadLocalRandom rand) {
        if (sweepStep == sweepLength) {
            if (sweepLength != 0) direction = -direction;
            sweepLength = rand.nextInt(4, 9);
            sweepStep = 0;
        }
        if (sweepStep == 0) {
            startPitch = current.getPitch();
            float amplitude = rand.nextFloat(72.0F, 89.0F);
            endPitch = startPitch > 0.0F ? -amplitude : amplitude;
        }

        // Accelerate through the middle of the sweep and slow down before reversing.
        double midpoint = (sweepStep + 0.5D) / sweepLength;
        float speed = 151.0F - 23.0F * (float) Math.cos(2.0D * Math.PI * midpoint);
        float yaw = current.getYaw() + direction * (speed + rand.nextFloat(-4.0F, 4.0F));

        sweepStep++;
        float progress = (float) sweepStep / sweepLength;
        float eased = progress * progress * (3.0F - 2.0F * progress);
        float pitch = startPitch + (endPitch - startPitch) * eased;
        return new Angle(yaw, MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    public void onAttack() {
        direction = -direction;
        sweepLength = 3;
        sweepStep = 0;
    }

    @Override
    public void onResetComplete() {
        attackLikely = false;
        direction = 1;
        sweepLength = 0;
        sweepStep = 0;
    }
}
