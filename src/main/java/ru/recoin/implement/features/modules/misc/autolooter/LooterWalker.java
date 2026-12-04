package ru.recoin.implement.features.modules.misc.autolooter;

import ru.recoin.common.util.other.BaritoneCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.features.modules.player.autobrew.BrewTurn;

import java.nio.charset.StandardCharsets;
import java.util.Random;

final class LooterWalker {
    enum Mode { PRECISE, FREE, STAND }

    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final Random rand = new Random();
    private final BrewTurn yawTurn = new BrewTurn();
    private final BrewTurn pitchTurn = new BrewTurn();

    private BlockPos goal;
    private int radius;
    private int ticks;
    private long progressAt;
    private double bestDistance;
    private BlockPos failedGoal;

    private String personaName;
    private int lookahead = 5, resumeDelayMax = 2;
    private float steerDeg = 25.0F, turnGain = 0.55F, turnTime = 1.5F, pitchBase = 6.0F, gateMean = 27.0F, gateSpread = 8.0F, gateHysteresis = 8.0F;
    private double wanderAmp = 0.25, wanderCorr = 0.98, wanderFastAmp = 0.06, wanderFastCorr = 0.9;
    private double pitchVelCorr = 0.72, pitchVelSigma = 1.2, pitchSpring = 0.025, pitchYawCouple = 0.06, pitchCorr = 0.97;
    private float deadFree = 6.0F, deadStand = 20.0F, deadPitch = 4.0F, bigErr = 35.0F, driftChance = 0.14F;
    private int refractMin = 4, refractSpan = 5;
    private double driftKeep = 0.92, driftSigmaYaw = 1.4, driftSigmaPitch = 1.2;

    private double wanderSlow, wanderFast;
    private float pitchTargetDeg = 6.0F;
    private double pitchVel;
    private float lastYawSeen;
    private boolean pitchInit, turning;
    private int coupleSign = 1;

    private boolean saccade, correcting;
    private float sacYaw, sacPitch, sacAmp;
    private int sacTicks, sinceEnd = 1000, refract = 4;
    private double driftYaw, driftPitch, driftVYaw, driftVPitch;
    private float turnGainDraw = 1.0F, gridYaw, gridPitch, residualYaw;

    boolean moveTo(BlockPos target, int targetRadius) {
        if (target == null) return false;
        if (mc.player == null) return false;
        if (isDriving() && target.equals(goal) && targetRadius == radius) return true;
        goal = target.toImmutable();
        radius = Math.max(0, targetRadius);
        progressAt = System.currentTimeMillis();
        bestDistance = Double.MAX_VALUE;
        Object baritone = BaritoneCompat.getPrimaryBaritone();
        if (radius == 0) BaritoneCompat.goBlock(baritone, goal);
        else BaritoneCompat.goNear(baritone, goal, radius);
        return true;
    }

    boolean isDriving() {
        return goal != null && BaritoneCompat.isPathing(BaritoneCompat.getPrimaryBaritone());
    }

    BlockPos takeFailedGoal() {
        BlockPos failed = failedGoal;
        failedGoal = null;
        return failed;
    }

    private double goalDistance() {
        return Math.sqrt(mc.player.squaredDistanceTo(Vec3d.ofCenter(goal)));
    }

    BlockPos goal() {
        return isDriving() ? goal : null;
    }

    void cancel() {
        goal = null;
        BaritoneCompat.cancelPathing(BaritoneCompat.getPrimaryBaritone());
    }

    void input(InputEvent event) {
    }

    void tick() {
        ticks++;
        if (goal == null || mc.player == null) return;
        double distance = goalDistance();
        if (!isDriving()) {
            if (distance > radius + 2.0) failedGoal = goal;
            goal = null;
            return;
        }
        long now = System.currentTimeMillis();
        if (distance < bestDistance - 0.5) {
            bestDistance = distance;
            progressAt = now;
        } else if (now - progressAt > 8000L) {
            failedGoal = goal;
            cancel();
        }
    }

    float angleTo(Vec3d point) {
        Vec3d eye = mc.player.getEyePos();
        double dx = point.x - eye.x, dy = point.y - eye.y, dz = point.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        return (float) Math.hypot(MathHelper.wrapDegrees(yaw - mc.player.getYaw()), MathHelper.wrapDegrees(pitch - mc.player.getPitch()));
    }

    void lookAt(Vec3d point) {
        float[] angles = angles(point);
        look(angles[0], angles[1], Mode.PRECISE);
    }

    void lookFree(Vec3d point) {
        float[] angles = angles(point);
        look(angles[0], angles[1], Mode.STAND);
    }

    private float[] angles(Vec3d point) {
        Vec3d eye = mc.player.getEyePos();
        double dx = point.x - eye.x, dy = point.y - eye.y, dz = point.z - eye.z;
        return new float[]{(float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F,
                (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))};
    }

    private void look(float targetYaw, float targetPitch, Mode mode) {
        loadPersona();
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        float[] gaze = gazeTarget(yaw, pitch, targetYaw, targetPitch, mode);
        float wantedYaw = yaw + MathHelper.wrapDegrees(gaze[0] - yaw);
        float wantedPitch = gaze[1];
        if (mode != Mode.PRECISE && !saccade) {
            yawTurn.reset();
            pitchTurn.reset();
        }
        float deltaYaw = MathHelper.wrapDegrees(wantedYaw - yaw);
        float jitter = 1.0F + (float) (rand.nextGaussian() * 0.06);
        if (Math.abs(deltaYaw) > 30.0F && Math.abs(residualYaw) < 10.0F) turnGainDraw = 0.75F + 0.6F * rand.nextFloat();
        float yawCap = BrewTurn.capFor(deltaYaw, turnGain * turnGainDraw, 10.0F, 35.0F) * jitter;
        float pitchCap = BrewTurn.capFor(wantedPitch - pitch, turnGain * 0.6F, 5.0F, 25.0F);
        float flickTime = turnTime / 1.5F * (mode == Mode.PRECISE ? 0.85F : 1.0F);
        float nextYaw = yawTurn.stepFlick(yaw, wantedYaw, true, flickTime, rand, yawCap, turnTime);
        float fraction = yawTurn.flickFraction();
        float step = MathHelper.wrapDegrees(nextYaw - yaw);
        if (fraction < 0.0F && Math.abs(step) > 2.0F) {
            float scaled = step * (float) Math.max(0.6, Math.min(1.4, 1.0 + rand.nextGaussian() * 0.18));
            if (Math.abs(scaled) > Math.abs(deltaYaw)) scaled = deltaYaw;
            nextYaw = yaw + scaled;
        }
        float nextPitch;
        if (fraction >= 0.0F) {
            nextPitch = pitch + (wantedPitch - pitch) * fraction;
            pitchTurn.reset();
        } else {
            nextPitch = pitchTurn.step(pitch, wantedPitch, false, pitchCap, turnTime * 0.7F);
        }
        if (mode != Mode.PRECISE && !saccade) {
            float[] drift = driftStep();
            nextYaw += drift[0];
            nextPitch += drift[1];
        }
        residualYaw = MathHelper.wrapDegrees(wantedYaw - nextYaw);
        nextPitch = MathHelper.clamp(nextPitch, -90.0F, 90.0F);
        mc.player.setYaw(onGrid(yaw, nextYaw, true));
        mc.player.setPitch(MathHelper.clamp(onGrid(pitch, nextPitch, false), -90.0F, 90.0F));
    }

    private float onGrid(float from, float to, boolean isYaw) {
        double sensitivity = mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2;
        float step = (float) (sensitivity * sensitivity * sensitivity * 8.0) * 0.15F;
        if (step <= 1.0E-6F) return to;
        float raw = to - from + (isYaw ? gridYaw : gridPitch);
        float snapped = Math.round(raw / step) * step;
        if (isYaw) gridYaw = raw - snapped;
        else gridPitch = raw - snapped;
        return from + snapped;
    }

    private float[] driftStep() {
        double scale = Math.sqrt(0.36);
        driftVYaw = driftVYaw * 0.8 + rand.nextGaussian() * driftSigmaYaw * 0.1 * scale;
        driftVPitch = driftVPitch * 0.8 + rand.nextGaussian() * driftSigmaPitch * 0.1 * scale;
        double nextYaw = driftYaw * driftKeep + driftVYaw;
        double nextPitch = driftPitch * driftKeep + driftVPitch;
        float[] delta = {(float) (nextYaw - driftYaw), (float) (nextPitch - driftPitch)};
        driftYaw = nextYaw;
        driftPitch = nextPitch;
        return delta;
    }

    private float land(float amount) {
        float abs = Math.abs(amount);
        double base = abs > 20.0F ? 0.92 : abs > 8.0F ? 0.97 : 1.0;
        double spread = abs > 20.0F ? 0.05 : 0.07;
        return (float) (amount * MathHelper.clamp(base + rand.nextGaussian() * spread, 0.75, 1.1));
    }

    private void startSaccade(float yaw, float pitch, float deltaYaw, float deltaPitch, boolean moveYaw, boolean movePitch) {
        float abs = Math.abs(deltaYaw);
        sacYaw = moveYaw ? yaw + land(deltaYaw) : yaw;
        sacPitch = !movePitch && !(abs > 20.0F) ? pitch : pitch + (float) (deltaPitch * MathHelper.clamp(1.0 + rand.nextGaussian() * 0.08, 0.8, 1.2));
        sacAmp = Math.max(abs, Math.abs(deltaPitch));
        correcting = moveYaw && abs > 20.0F;
        saccade = true;
        sacTicks = 0;
    }

    private float[] gazeTarget(float yaw, float pitch, float targetYaw, float targetPitch, Mode mode) {
        float deltaYaw = MathHelper.wrapDegrees(targetYaw - yaw);
        float deltaPitch = targetPitch - pitch;
        if (mode == Mode.PRECISE) {
            saccade = false;
            correcting = false;
            sinceEnd = 1000;
            return new float[]{yaw + deltaYaw, targetPitch};
        }
        boolean stand = mode == Mode.STAND;
        float deadYaw = stand ? deadStand : deadFree;
        float deadP = stand ? deadPitch * 2.0F : deadPitch;
        if (saccade) {
            sacTicks++;
            if (Math.abs(MathHelper.wrapDegrees(targetYaw - sacYaw)) > Math.max(10.0F, 0.4F * sacAmp)) {
                startSaccade(yaw, pitch, deltaYaw, deltaPitch, true, true);
                return new float[]{sacYaw, sacPitch};
            }
            boolean arrived = Math.abs(MathHelper.wrapDegrees(sacYaw - yaw)) < 0.35F && Math.abs(sacPitch - pitch) < 0.35F;
            if (!arrived && sacTicks <= 14) return new float[]{sacYaw, sacPitch};
            saccade = false;
            sinceEnd = 0;
            refract = refractMin + (refractSpan > 0 ? rand.nextInt(refractSpan + 1) : 0);
        }
        sinceEnd++;
        float absYaw = Math.abs(deltaYaw), absPitch = Math.abs(deltaPitch);
        if (absYaw > bigErr) {
            startSaccade(yaw, pitch, deltaYaw, deltaPitch, true, true);
            return new float[]{sacYaw, sacPitch};
        }
        if (sinceEnd >= refract) {
            float threshold = correcting ? Math.max(2.5F, 0.45F * deadYaw) : deadYaw;
            boolean moveYaw = absYaw > threshold;
            boolean movePitch = absPitch > deadP;
            if (!moveYaw && !stand && absYaw > 1.5F && rand.nextFloat() < driftChance) moveYaw = true;
            if (moveYaw || movePitch) {
                startSaccade(yaw, pitch, deltaYaw, deltaPitch, moveYaw, movePitch || absPitch > 0.5F * deadP);
                return new float[]{sacYaw, sacPitch};
            }
        }
        return new float[]{yaw, pitch};
    }

    private void loadPersona() {
        String name = mc.player.getName().getString();
        if (name.equals(personaName)) return;
        personaName = name;
        long hash = -3750763034362895579L;
        for (byte value : name.getBytes(StandardCharsets.UTF_8)) {
            hash ^= value & 0xFF;
            hash *= 1099511628211L;
        }
        Random r = new Random(hash);
        r.nextDouble();
        lookahead = 4 + r.nextInt(4);
        wanderAmp = 0.2 + 0.1 * r.nextDouble();
        wanderCorr = 0.975 + 0.015 * r.nextDouble();
        wanderFastAmp = 0.05 + 0.03 * r.nextDouble();
        wanderFastCorr = 0.88 + 0.06 * r.nextDouble();
        steerDeg = (float) (22.0 + 8.0 * r.nextDouble());
        gateMean = (float) (22.0 + 10.0 * r.nextDouble());
        gateSpread = (float) (6.0 + 4.0 * r.nextDouble());
        gateHysteresis = (float) (5.0 + 6.0 * r.nextDouble());
        resumeDelayMax = (int) Math.max(1L, Math.round((3 + r.nextInt(7)) * 0.3));
        turnGain = (float) (0.45 + 0.2 * r.nextDouble());
        turnTime = (float) (1.2 + 0.6 * r.nextDouble());
        pitchBase = (float) (2.0 + 10.0 * r.nextDouble());
        r.nextDouble();
        pitchCorr = 0.96 + 0.025 * r.nextDouble();
        pitchVelCorr = 0.68 + 0.08 * r.nextDouble();
        pitchVelSigma = 1.0 + 0.4 * r.nextDouble();
        pitchSpring = 0.02 + 0.01 * r.nextDouble();
        pitchYawCouple = 0.04 + 0.04 * r.nextDouble();
        r.nextDouble();
        deadFree = (float) (5.0 + 3.0 * r.nextDouble());
        deadStand = (float) (16.0 + 8.0 * r.nextDouble());
        deadPitch = (float) (3.0 + 2.0 * r.nextDouble());
        bigErr = (float) (30.0 + 10.0 * r.nextDouble());
        refractMin = 3 + r.nextInt(3);
        refractSpan = 4 + r.nextInt(3);
        driftChance = (float) (0.08 + 0.12 * r.nextDouble());
        r.nextDouble();
        driftSigmaYaw = 1.1 + 0.6 * r.nextDouble();
        driftSigmaPitch = 1.0 + 0.5 * r.nextDouble();
        driftKeep = 1.0 - 1.0 / Math.max(1.0, 10.0 + 5.0 * r.nextDouble());
    }
}
