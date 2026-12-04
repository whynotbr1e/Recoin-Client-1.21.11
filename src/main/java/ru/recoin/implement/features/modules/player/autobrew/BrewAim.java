package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.nio.charset.StandardCharsets;
import java.util.Random;

public class BrewAim {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final Random random = new Random();
    private final BrewTurn yawTurn = new BrewTurn();
    private final BrewTurn pitchTurn = new BrewTurn();
    public BlockPos block;
    public Vec3d point;
    public Vec3d eyeAt;
    public int settleTicks;
    public int repicks;
    public int lastAimTick = Integer.MIN_VALUE;
    private String personaName;
    private float turnGain;
    private float turnTime;

    public void reset() {
        block = null;
        point = null;
        eyeAt = null;
        settleTicks = 0;
        repicks = 0;
        yawTurn.reset();
        pitchTurn.reset();
    }

    public float[] anglesTo(Vec3d target) {
        Vec3d eye = mc.player.getEyePos();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    public static float distance(float yawA, float pitchA, float yawB, float pitchB) {
        return (float) Math.hypot(MathHelper.wrapDegrees(yawB - yawA), pitchB - pitchA);
    }

    private float gcd() {
        double sensitivity = mc.options.getMouseSensitivity().getValue();
        return (float) (Math.pow(sensitivity * 0.6000000238418579 + 0.20000000298023224, 3.0) * 8.0 * 0.15);
    }

    private static long hash64(String text) {
        long hash = -3750763034362895579L;
        for (byte value : text.getBytes(StandardCharsets.UTF_8)) {
            hash ^= value & 0xFF;
            hash *= 1099511628211L;
        }
        return hash;
    }

    private void loadPersona() {
        String name = mc.player.getName().getString();
        if (name.equals(personaName)) return;
        personaName = name;
        Random seeded = new Random(hash64(name));
        seeded.nextDouble();
        seeded.nextInt(4);
        for (int i = 0; i < 8; i++) {
            seeded.nextDouble();
        }
        seeded.nextInt(7);
        turnGain = (float) (0.45 + 0.2 * seeded.nextDouble());
        turnTime = (float) (1.2 + 0.6 * seeded.nextDouble());
    }

    private float[] step(float targetYaw, float targetPitch) {
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        float deltaYaw = MathHelper.wrapDegrees(targetYaw - yaw);
        float unwrapped = yaw + deltaYaw;
        float deltaPitch = targetPitch - pitch;
        if (Math.hypot(deltaYaw, deltaPitch) <= 3.0) {
            yawTurn.reset();
            pitchTurn.reset();
            float threshold = gcd();
            if (Math.abs(deltaYaw) <= threshold && Math.abs(deltaPitch) <= threshold) return new float[]{yaw, pitch};
            return new float[]{unwrapped, targetPitch};
        }
        loadPersona();
        float flickTime = turnTime / 1.5F;
        float yawCap = BrewTurn.capFor(deltaYaw, turnGain, 10.0F, 35.0F);
        float pitchCap = BrewTurn.capFor(deltaPitch, turnGain * 0.6F, 5.0F, 25.0F);
        float nextYaw;
        float nextPitch;
        if (Math.abs(deltaYaw) >= Math.abs(deltaPitch)) {
            nextYaw = yawTurn.stepFlick(yaw, unwrapped, true, flickTime, random, yawCap, turnTime);
            float fraction = yawTurn.flickFraction();
            if (fraction >= 0.0F) {
                nextPitch = pitch + deltaPitch * fraction;
                pitchTurn.reset();
            } else {
                nextPitch = pitchTurn.step(pitch, targetPitch, false, pitchCap, turnTime * 0.7F);
            }
        } else {
            nextPitch = pitchTurn.stepFlick(pitch, targetPitch, false, flickTime, random, pitchCap, turnTime);
            float fraction = pitchTurn.flickFraction();
            if (fraction >= 0.0F) {
                nextYaw = yaw + deltaYaw * fraction;
                yawTurn.reset();
            } else {
                nextYaw = yawTurn.step(yaw, unwrapped, true, yawCap, turnTime);
            }
        }
        return new float[]{nextYaw, MathHelper.clamp(nextPitch, -90.0F, 90.0F)};
    }

    private float snap(float delta) {
        float step = gcd();
        return step <= 1.0E-6F ? delta : Math.round(delta / step) * step;
    }

    public boolean apply(Vec3d target) {
        float[] angles = anglesTo(target);
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        float[] next = step(angles[0], angles[1]);
        float deltaYaw = MathHelper.clamp(MathHelper.wrapDegrees(next[0] - yaw), -180.0F, 180.0F);
        float deltaPitch = MathHelper.clamp(next[1] - pitch, -20.0F, 20.0F);
        float nextYaw = yaw + snap(deltaYaw);
        float nextPitch = MathHelper.clamp(pitch + snap(deltaPitch), -90.0F, 90.0F);
        mc.player.setYaw(nextYaw);
        mc.player.setPitch(nextPitch);
        return nextYaw == yaw && nextPitch == pitch;
    }
}
