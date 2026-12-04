package ru.recoin.common.util.warden;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;

import java.util.Locale;

public final class HumanMovementProfile implements QuickImports {
    public static final HumanMovementProfile INSTANCE = new HumanMovementProfile();

    private float turnRate = 8.5F;
    private float turnPeak = 21.0F;
    private float sprintRun = 5_200.0F;
    private float sprintBreak = 420.0F;
    private float lateral = 0.21F;
    private float pitchRest = 12.0F;
    private float pitchJitter = 1.1F;
    private long samples;

    private boolean previousValid;
    private float previousYaw;
    private float previousPitch;
    private boolean previousSprinting;
    private long sprintStateSince;

    private HumanMovementProfile() {}

    public void record() {
        if (mc.player == null || mc.world == null || mc.currentScreen != null || HumanWalker.INSTANCE.isDriving()
                || !manualMovement()) {
            previousValid = false;
            sprintStateSince = 0L;
            return;
        }
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        long now = System.currentTimeMillis();
        if (previousValid) {
            float yawDelta = Math.abs(MathHelper.wrapDegrees(yaw - previousYaw));
            if (yawDelta > 0.5F && yawDelta < 60.0F) {
                turnRate = ema(turnRate, yawDelta, 0.01F);
                turnPeak += yawDelta > turnPeak ? (yawDelta - turnPeak) * 0.05F : (yawDelta - turnPeak) * 0.004F;
            }
            float pitchDelta = Math.abs(pitch - previousPitch);
            if (pitchDelta < 10.0F) pitchJitter = ema(pitchJitter, pitchDelta, 0.01F);
        }
        Vec3d velocity = mc.player.getVelocity();
        double speed = Math.hypot(velocity.x, velocity.z);
        if (mc.player.isOnGround() && speed > 0.15D) {
            pitchRest = ema(pitchRest, pitch, 0.005F);
            if (Math.abs(velocity.x) > Math.abs(velocity.z) * 3.0D) {
                lateral = ema(lateral, (float) Math.abs(MathHelper.fractionalPart(mc.player.getZ()) - 0.5D), 0.004F);
            } else if (Math.abs(velocity.z) > Math.abs(velocity.x) * 3.0D) {
                lateral = ema(lateral, (float) Math.abs(MathHelper.fractionalPart(mc.player.getX()) - 0.5D), 0.004F);
            }
        }
        boolean sprinting = mc.player.isSprinting();
        if (sprintStateSince == 0L) {
            sprintStateSince = now;
        } else if (sprinting != previousSprinting) {
            float duration = now - sprintStateSince;
            if (previousSprinting) sprintRun = ema(sprintRun, duration, 0.1F);
            else if (duration < 3_000.0F) sprintBreak = ema(sprintBreak, duration, 0.1F);
            sprintStateSince = now;
        }
        previousSprinting = sprinting;
        previousYaw = yaw;
        previousPitch = pitch;
        previousValid = true;
        samples++;
        clamp();
    }

    private boolean manualMovement() {
        return PlayerIntersectionUtil.isKey(mc.options.forwardKey) || PlayerIntersectionUtil.isKey(mc.options.backKey)
                || PlayerIntersectionUtil.isKey(mc.options.leftKey) || PlayerIntersectionUtil.isKey(mc.options.rightKey);
    }

    public String save() {
        return String.format(Locale.ROOT, "t=%.3f;p=%.3f;r=%.1f;b=%.1f;l=%.4f;pr=%.3f;pj=%.3f;n=%d",
                turnRate, turnPeak, sprintRun, sprintBreak, lateral, pitchRest, pitchJitter, samples);
    }

    public void load(String text) {
        if (text == null || text.isBlank()) return;
        for (String part : text.split(";")) {
            String[] pair = part.split("=", 2);
            if (pair.length != 2) continue;
            try {
                switch (pair[0]) {
                    case "t" -> turnRate = Float.parseFloat(pair[1]);
                    case "p" -> turnPeak = Float.parseFloat(pair[1]);
                    case "r" -> sprintRun = Float.parseFloat(pair[1]);
                    case "b" -> sprintBreak = Float.parseFloat(pair[1]);
                    case "l" -> lateral = Float.parseFloat(pair[1]);
                    case "pr" -> pitchRest = Float.parseFloat(pair[1]);
                    case "pj" -> pitchJitter = Float.parseFloat(pair[1]);
                    case "n" -> samples = Long.parseLong(pair[1]);
                    default -> {}
                }
            } catch (NumberFormatException ignored) {
            }
        }
        clamp();
    }

    private void clamp() {
        turnRate = MathHelper.clamp(turnRate, 3.0F, 18.0F);
        turnPeak = MathHelper.clamp(turnPeak, turnRate + 2.0F, 40.0F);
        sprintRun = MathHelper.clamp(sprintRun, 1_500.0F, 15_000.0F);
        sprintBreak = MathHelper.clamp(sprintBreak, 150.0F, 1_800.0F);
        lateral = MathHelper.clamp(lateral, 0.06F, 0.32F);
        pitchRest = MathHelper.clamp(pitchRest, -10.0F, 40.0F);
        pitchJitter = MathHelper.clamp(pitchJitter, 0.2F, 4.0F);
    }

    private static float ema(float current, float sample, float weight) {
        return current + (sample - current) * weight;
    }

    public float turnRate() { return turnRate; }
    public float turnPeak() { return turnPeak; }
    public float sprintRun() { return sprintRun; }
    public float sprintBreak() { return sprintBreak; }
    public float lateral() { return lateral; }
    public float pitchRest() { return pitchRest; }
    public float pitchJitter() { return pitchJitter; }
    public long samples() { return samples; }
}
