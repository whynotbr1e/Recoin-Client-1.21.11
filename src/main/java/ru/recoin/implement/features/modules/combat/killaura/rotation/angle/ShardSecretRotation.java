package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackHandler;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackPerpetrator.AttackPerpetratorConfigurable;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;

public final class ShardSecretRotation extends AngleSmoothMode {
    private static final float YAW_AMPLITUDE = 40f;
    private static final float PITCH_AMPLITUDE = 35f;
    private static final int BRAKE_TICKS = 4;

    private int ticksToAttack = Integer.MAX_VALUE;
    private float shakeBlend = 1f;
    private boolean positive = true;
    private Entity lastTarget;
    private int windowTick;
    private int lastTick;
    private Angle lastRotation;

    public ShardSecretRotation() {
        super("Shard");
    }

    public void updateAttackWindow(AttackHandler handler, AttackPerpetratorConfigurable config) {
        windowTick = mc.player.age;
        ticksToAttack = Integer.MAX_VALUE;
        if (!handler.isWithinAttackRange(config)) return;
        for (int tick = 0; tick <= BRAKE_TICKS; tick++) {
            if (handler.canCrit(config, tick)) {
                ticksToAttack = tick;
                break;
            }
        }
    }

    public boolean isReadyToAttack(Entity target) {
        return lastRotation != null && target == lastTarget && lastTick == windowTick && shakeBlend == 0f;
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d vec, Entity entity) {
        if (current == null || target == null || entity == null || mc.player == null) {
            lastRotation = null;
            lastTarget = null;
            if (target == null) return current;
            return entity == null || current == null ? target : current;
        }
        int tick = mc.player.age;
        if (entity == lastTarget && tick == lastTick && lastRotation != null) return lastRotation;
        if (entity != lastTarget || tick != lastTick + 1) {
            shakeBlend = 1f;
            positive = true;
        }
        boolean prepareAttack = ticksToAttack <= BRAKE_TICKS;
        shakeBlend = MathHelper.clamp(shakeBlend + (prepareAttack ? -1f : 1f) / BRAKE_TICKS, 0f, 1f);
        if (prepareAttack) shakeBlend = Math.min(shakeBlend, ticksToAttack / (float) BRAKE_TICKS);
        float amplitude = shakeBlend * shakeBlend * (3f - 2f * shakeBlend);
        float offset = positive ? amplitude : -amplitude;
        positive = !positive;

        float yawDelta = MathHelper.wrapDegrees(target.getYaw() + offset * YAW_AMPLITUDE - current.getYaw());
        float pitch = MathHelper.clamp(target.getPitch() + offset * PITCH_AMPLITUDE, -89.5f, 89.5f);
        lastRotation = new Angle(current.getYaw() + RotationMath.snapDelta(yawDelta),
                MathHelper.clamp(current.getPitch() + RotationMath.snapDelta(pitch - current.getPitch()), -89.5f, 89.5f));
        lastTarget = entity;
        lastTick = tick;
        return lastRotation;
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
