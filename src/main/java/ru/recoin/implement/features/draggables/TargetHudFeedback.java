package ru.recoin.implement.features.draggables;

import java.util.UUID;

public final class TargetHudFeedback {
    private static final long COMBAT_TIMEOUT = 10_000L;
    private UUID opponent;
    private long attackedAt;

    public void attack(UUID target, long now) {
        opponent = target;
        attackedAt = now;
    }

    public int advantage(UUID target, float playerHealth, float targetHealth, long now) {
        if (opponent == null || !opponent.equals(target) || now < attackedAt || now - attackedAt > COMBAT_TIMEOUT
                || !Float.isFinite(playerHealth) || !Float.isFinite(targetHealth)
                || playerHealth < 0.0F || targetHealth < 0.0F) return 0;
        if (playerHealth > targetHealth + 0.05F) return 1;
        if (targetHealth > playerHealth + 0.05F) return -1;
        return 0;
    }

    public void clear() {
        opponent = null;
    }
}
