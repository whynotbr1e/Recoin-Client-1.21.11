package ru.recoin.implement.features.modules.combat.killaura.rotation.frame;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.math.MathHelper;
import ru.recoin.common.util.combat.CombatRandom;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.features.modules.combat.Aura;

import java.lang.ref.WeakReference;
import java.util.SplittableRandom;

@UtilityClass
public class AuraAttackClock {
    private long lastAttackMs = System.currentTimeMillis();
    private int attackCount;
    private int attackThreshold = 3;
    private int auraAttacks;

    private final int PATTERN_SIZE = 100;
    private final long[] PATTERN = new long[PATTERN_SIZE];
    private SplittableRandom random;
    private WeakReference<Object> connectionRef = new WeakReference<>(null);
    private double baseDelay, concentration, outlierChance, driftAmplitude, driftDecay, smoothing, drift;
    private double lastDelay = -1.0D;
    private int patternIndex;

    public void onAttack() {
        lastAttackMs = System.currentTimeMillis();
        auraAttacks++;
        advancePattern();
        if (attackCount >= attackThreshold) {
            if (attackCount > 0) {
                attackCount = 0;
                attackThreshold = ServerUtil.isFunTime() ? CombatRandom.randomInt(9, 15) : CombatRandom.randomInt(2, 5);
            }
        } else {
            attackCount++;
        }
    }

    public int getAuraAttacks() {
        return auraAttacks;
    }

    public long getCooldownMs() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return 450L;
        Aura aura = Aura.getInstance();
        if (aura != null && aura.isState() && aura.getPvpMode().isSelected("1.8")) return 45L;
        if (ServerUtil.isSpookyTime()) return spookyTimeCooldown();
        return currentPatternDelay();
    }

    public boolean hasCooldownPassed(long offset) {
        return MinecraftClient.getInstance().player != null && getElapsedMs() >= getCooldownMs() + offset;
    }

    public boolean hasElapsed(long ms) {
        return getElapsedMs() >= ms;
    }

    public float getCooldownProgress() {
        if (MinecraftClient.getInstance().player == null) return 0.0F;
        return Math.min((float) getElapsedMs() / (float) getCooldownMs(), 1.0F);
    }

    public long getElapsedMs() {
        return System.currentTimeMillis() - lastAttackMs;
    }

    private long spookyTimeCooldown() {
        double attackSpeed = MinecraftClient.getInstance().player.getAttributeValue(EntityAttributes.ATTACK_SPEED);
        long cooldown = (long) (1.0D / attackSpeed * 1000.0D * 0.8F);
        if (attackSpeed == 4.0D || attackSpeed == 4.4000000059604645D || attackSpeed == 4.800000011920929D) cooldown = 450L;
        cooldown = Math.max(cooldown, 512L);
        if (attackCount >= attackThreshold) cooldown += 100L;
        return cooldown;
    }

    private long currentPatternDelay() {
        ensureSeeded();
        return PATTERN[patternIndex];
    }

    private void advancePattern() {
        ensureSeeded();
        if (++patternIndex >= PATTERN_SIZE) regenerate();
    }

    private void ensureSeeded() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (random != null && connectionRef.get() == handler) return;
        connectionRef = new WeakReference<>(handler);
        String name = mc.getSession() != null ? mc.getSession().getUsername() : "";
        long seed = name.hashCode() * -7046029254386353131L ^ System.currentTimeMillis();
        random = new SplittableRandom(seed);
        baseDelay = 505.0D + random.nextDouble() * 50.0D;
        concentration = 3.0D + random.nextDouble() * 6.0D;
        outlierChance = 0.03D + random.nextDouble() * 0.07D;
        driftAmplitude = 8.0D + random.nextDouble() * 12.0D;
        driftDecay = 0.06D + random.nextDouble() * 0.06D;
        smoothing = 0.15D + random.nextDouble() * 0.2D;
        drift = 0.0D;
        lastDelay = -1.0D;
        regenerate();
    }

    private void regenerate() {
        for (int i = 0; i < PATTERN_SIZE; i++) {
            drift = MathHelper.clamp(drift - driftDecay * drift + random.nextGaussian() * driftAmplitude * 0.5D, -driftAmplitude, driftAmplitude);
            double base = baseDelay + drift;
            double delay;
            if (random.nextDouble() < outlierChance) {
                delay = 482.0D + random.nextDouble() * 16.0D;
            } else {
                double bias = MathHelper.clamp((base - 460.0D) / 190.0D, 0.08D, 0.92D);
                delay = 460.0D + 190.0D * sampleBeta(1.0D + bias * concentration, 1.0D + (1.0D - bias) * concentration);
                if (lastDelay >= 0.0D) delay = MathHelper.clamp(delay + smoothing * (lastDelay - base), 460.0D, 650.0D);
            }
            lastDelay = delay;
            PATTERN[i] = Math.round(delay);
        }
        patternIndex = 0;
    }

    private double sampleBeta(double alpha, double beta) {
        double x = sampleGamma(alpha);
        return x / (x + sampleGamma(beta));
    }

    private double sampleGamma(double shape) {
        if (shape < 1.0D) return sampleGamma(shape + 1.0D) * Math.pow(random.nextDouble(), 1.0D / shape);
        double d = shape - 1.0D / 3.0D;
        double c = 1.0D / Math.sqrt(9.0D * d);
        while (true) {
            double x = random.nextGaussian();
            double v = 1.0D + c * x;
            if (v <= 0.0D) continue;
            v = v * v * v;
            double u = random.nextDouble();
            if (u < 1.0D - 0.0331D * x * x * x * x) return d * v;
            if (Math.log(u) < 0.5D * x * x + d * (1.0D - v + Math.log(v))) return d * v;
        }
    }
}
