package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

import java.util.concurrent.ThreadLocalRandom;

public final class ShardSmoothMode extends AngleSmoothMode {
    private LivingEntity armed;

    public ShardSmoothMode() {
        super("Shard");
    }

    public boolean armedFor(LivingEntity target) {
        return armed != null && armed == target;
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle requested, Vec3d vector, Entity entity) {
        return requested;
    }

    @Override
    public boolean snapsSensitivity() {
        return true;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }

    private static final int CYCLE = 10;

    private int ticks;
    private float spinYaw;
    private boolean spinInit;
    private int nextBurstAt = 40;
    private int burstTicksLeft;
    private int burstType;

    public Angle tick(LivingEntity target, Vec3d aimPoint, boolean attackLikely) {
        var player = mc.player;
        armed = null;
        if (player == null || target == null || aimPoint == null) {
            return null;
        }
        ThreadLocalRandom rand = ThreadLocalRandom.current();
        Vec3d eye = player.getEyePos();
        Vec3d delta = aimPoint.subtract(eye);
        double horizontal = Math.hypot(delta.x, delta.z);
        float aimYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float aimPitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));

        if (attackLikely) {
            // Hit tick: dead-on aim with a whisper of human noise so the
            // strike itself registers a proper crit through the box center.
            armed = target;
            spinInit = false;
            Angle result = new Angle(
                    aimYaw + (float) (rand.nextDouble() - 0.5D) * 1.6F,
                    MathHelper.clamp(aimPitch + (float) (rand.nextDouble() - 0.5D) * 1.2F, -90.0F, 90.0F));
            ticks++;
            return result;
        }

        if (!spinInit) {
            RotationController controller = RotationController.INSTANCE;
            spinYaw = controller.hasActiveRotation() ? controller.getServerAngle().getYaw() : player.getYaw();
            spinInit = true;
        }

        // Seizure snap every ~1.3-2 seconds: violent pitch slams / yaw flips
        // stacked on the regular cycle. Never fires on an attackLikely tick.
        if (ticks >= nextBurstAt) {
            burstTicksLeft = 3;
            burstType = (burstType + 1) % 5;
            nextBurstAt = ticks + 26 + rand.nextInt(15);
        }
        if (burstTicksLeft > 0) {
            burstTicksLeft--;
            float yaw;
            float pitch;
            switch (burstType) {
                case 0 -> {
                    spinYaw += 180.0F;
                    yaw = spinYaw;
                    pitch = -90.0F;
                }
                case 1 -> {
                    spinYaw -= 180.0F;
                    yaw = spinYaw;
                    pitch = 90.0F;
                }
                case 2 -> {
                    spinYaw += 180.0F;
                    yaw = spinYaw;
                    pitch = aimPitch;
                }
                case 3 -> {
                    yaw = aimYaw + 180.0F;
                    pitch = aimPitch > 0.0F ? -90.0F : 90.0F;
                }
                default -> {
                    yaw = aimYaw + (float) (rand.nextDouble() - 0.5D) * 360.0F;
                    pitch = rand.nextBoolean() ? -90.0F : 90.0F;
                }
            }
            Angle result = new Angle(yaw, MathHelper.clamp(pitch, -90.0F, 90.0F));
            ticks++;
            return result;
        }

        int phase = ticks % CYCLE;
        float yaw;
        float pitch;
        switch (phase) {
            // Straight up at full lock, spinning fast while staring at the sky.
            case 0 -> {
                spinYaw += 120.0F;
                yaw = spinYaw;
                pitch = -90.0F;
            }
            // Straight down, half-turn counter-flips per tick.
            case 1 -> {
                spinYaw -= 180.0F;
                yaw = spinYaw;
                pitch = 90.0F;
            }
            // Full 360 barrel spin (3 ticks per revolution), pitch flailing hard.
            case 2, 3, 4 -> {
                spinYaw += 120.0F;
                yaw = spinYaw;
                pitch = aimPitch + (float) Math.sin(ticks * 3.1D) * 85.0F;
            }
            // Snap jitter: near-full left/right alternation with pitch flips.
            case 5 -> {
                boolean left = ticks % 2 == 0;
                yaw = aimYaw + (left ? 170.0F : -170.0F);
                pitch = aimPitch + (left ? -85.0F : 85.0F);
            }
            // Headbang: pitch slamming past the target up/down at the stops.
            case 6 -> {
                yaw = aimYaw + (float) (rand.nextDouble() - 0.5D) * 140.0F;
                pitch = aimPitch + (ticks % 2 == 0 ? 89.0F : -89.0F);
            }
            // Reverse half-turn unwind with violent cosine pitch.
            default -> {
                spinYaw -= 180.0F;
                yaw = spinYaw;
                pitch = (float) Math.cos(ticks * 4.2D) * 90.0F;
            }
        }

        // Erratic phase skipping: sometimes the pattern itself jumps ahead.
        if (rand.nextFloat() < 0.12F) {
            ticks += rand.nextInt(3);
        }

        // Permanent heavy tremor on top of every wild phase.
        yaw += (float) (rand.nextDouble() - 0.5D) * 55.0F;
        pitch += (float) (rand.nextDouble() - 0.5D) * 35.0F;
        Angle result = new Angle(yaw, MathHelper.clamp(pitch, -90.0F, 90.0F));
        ticks++;
        return result;
    }

    public void onAttack() {
        armed = null;
        // Kick straight into the barrel-spin phase and fire a seizure burst
        // on the next non-hit tick after a landed hit.
        ticks = 2;
        nextBurstAt = 2;
    }

    public void reset() {
        armed = null;
        ticks = 0;
        spinYaw = 0.0F;
        spinInit = false;
        nextBurstAt = 40;
        burstTicksLeft = 0;
        burstType = 0;
    }
}
