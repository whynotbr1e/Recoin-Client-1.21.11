package ru.recoin.implement.features.modules.combat.killaura.attack;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.common.QuickImports;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class ClickScheduler implements QuickImports {
    long lastClickTime = System.currentTimeMillis();

    public boolean isCooldownComplete(int ticks) {
        return isCooldownCompleteWithin(Math.max(0, ticks) * 50L);
    }

    public boolean isCooldownCompleteWithin(long leadMs) {
        long safeLeadMs = Math.max(0L, leadMs);
        float predictedTickDelta = 0.5F + safeLeadMs / 50.0F;
        long remainingClickDelay = Math.max(0L, 250L - safeLeadMs);
        return mc.player != null
                && mc.player.getAttackCooldownProgress(predictedTickDelta) >= 0.9F
                && lastClickPassed() >= remainingClickDelay;
    }

    public boolean hasTicksElapsedSinceLastClick(int ticks) {
        return lastClickPassed() >= (ticks * 20L);
    }

    public long lastClickPassed() {
            return System.currentTimeMillis() - lastClickTime;
    }

    public void recalculate() {
            lastClickTime = System.currentTimeMillis();
    }
    public boolean hasMsElapsedSinceLastClick(long ms) {
        return lastClickPassed() >= ms;
    }
}
