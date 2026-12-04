package ru.recoin.implement.features.modules.combat.aim;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.security.SecureRandom;

public class FTAimMode extends AimMode {
    private final SecureRandom secureRandom = new SecureRandom();
    private int attackCount = 0;
    private long lastAttackTime = System.currentTimeMillis();
    private boolean aggressive = false;

    public FTAimMode() {
        super("FT");
    }

    public void setAggressive(boolean aggressive) {
        this.aggressive = aggressive;
    }

    public void onAttack() {
        attackCount++;
        lastAttackTime = System.currentTimeMillis();
    }

    public void reset() {
        attackCount = 0;
        aggressive = false;
        lastAttackTime = System.currentTimeMillis();
    }

    @Override
    public Angle calculateRotation(Angle currentAngle, Angle targetAngle, Vec3d aimPoint, Entity entity) {
        Angle delta = AngleUtil.calculateDelta(currentAngle, targetAngle);
        float yawDelta = delta.getYaw();
        float pitchDelta = delta.getPitch();
        float rotationDifference = (float) Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta));

        if (rotationDifference < 1.0E-4F) {
            return new Angle(targetAngle.getYaw(), targetAngle.getPitch());
        }

        if (entity != null) {
            float speedFactor = aggressive ? 1.0F : (secureRandom.nextBoolean() ? 0.4F : 0.2F);
            float yawLimit = Math.abs(yawDelta / rotationDifference) * 180.0F;
            float pitchLimit = Math.abs(pitchDelta / rotationDifference) * 180.0F;
            float moveYaw = MathHelper.clamp(yawDelta, -yawLimit, yawLimit);
            float movePitch = MathHelper.clamp(pitchDelta, -pitchLimit, pitchLimit);

            Angle angle = new Angle(currentAngle.getYaw(), currentAngle.getPitch());
            angle.setYaw(MathHelper.lerp(randomRange(speedFactor, speedFactor + 0.2F), currentAngle.getYaw(), currentAngle.getYaw() + moveYaw));
            angle.setPitch(MathHelper.clamp(
                    MathHelper.lerp(randomRange(speedFactor, speedFactor + 0.2F), currentAngle.getPitch(), currentAngle.getPitch() + movePitch),
                    -90.0F,
                    90.0F
            ));
            return angle;
        }

        int modeIndex = attackCount % 3;
        float speedFactor = hasElapsed(430L) ? (secureRandom.nextBoolean() ? 0.4F : 0.2F) : -0.2F;
        float timeFactor = (float) getElapsedTime() / 40.0F + attackCount % 6;

        Angle randomAngle = switch (modeIndex) {
            case 0 -> new Angle((float) Math.cos(timeFactor), (float) Math.sin(timeFactor));
            case 1 -> new Angle((float) Math.sin(timeFactor), (float) Math.cos(timeFactor));
            case 2 -> new Angle((float) Math.sin(timeFactor), (float) -Math.cos(timeFactor));
            default -> new Angle((float) -Math.cos(timeFactor), (float) Math.sin(timeFactor));
        };

        float extraYaw = !hasElapsed(2000L) ? randomRange(12.0F, 24.0F) * randomAngle.getYaw() : 0.0F;
        float pitchWave = randomRange(0.0F, 2.0F) * (float) Math.cos(System.currentTimeMillis() / 5000.0);
        float extraPitch = !hasElapsed(2000L) ? randomRange(2.0F, 6.0F) * randomAngle.getPitch() + pitchWave : 0.0F;

        float yawLimit = Math.abs(yawDelta / rotationDifference) * 180.0F;
        float pitchLimit = Math.abs(pitchDelta / rotationDifference) * 180.0F;
        float moveYaw = MathHelper.clamp(yawDelta, -yawLimit, yawLimit);
        float movePitch = MathHelper.clamp(pitchDelta, -pitchLimit, pitchLimit);
        float lerpFactor = MathHelper.clamp(randomRange(speedFactor, speedFactor + 0.2F), 0.0F, 1.0F);

        Angle angle = new Angle(currentAngle.getYaw(), currentAngle.getPitch());
        angle.setYaw(MathHelper.lerp(lerpFactor, currentAngle.getYaw(), currentAngle.getYaw() + moveYaw) + extraYaw);
        angle.setPitch(MathHelper.clamp(
                MathHelper.lerp(lerpFactor, currentAngle.getPitch(), currentAngle.getPitch() + movePitch) + extraPitch,
                -90.0F,
                90.0F
        ));
        return angle;
    }

    private boolean hasElapsed(long delay) {
        return System.currentTimeMillis() - delay >= lastAttackTime;
    }

    private long getElapsedTime() {
        return System.currentTimeMillis() - lastAttackTime;
    }

    private float randomRange(float min, float max) {
        return MathHelper.lerp(secureRandom.nextFloat(), min, max);
    }
}
