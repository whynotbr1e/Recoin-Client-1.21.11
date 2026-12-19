package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;

public final class FunTimeCombatRules {
    private FunTimeCombatRules() {}

    public static int ticksUntilDescent(double velocity, double gravity, int limit) {
        int ticks = 1;
        while (velocity >= 0.0 && ticks < limit) {
            velocity = (velocity - gravity) * 0.98;
            ticks++;
        }
        return ticks;
    }

    public record CriticalState(boolean onlyCritical, boolean smartCritical, boolean water, boolean web,
                                boolean restrictedEffect, boolean onGround, boolean jumpPressed, boolean inputJump,
                                boolean mace, boolean smashReady, float cooldown, double fallDistance,
                                boolean climbing, boolean immobile, boolean riding, boolean sprinting) {}

    public static boolean criticalAllowed(CriticalState state, boolean preparing) {
        if (!state.onlyCritical || state.water || state.web || state.restrictedEffect) return true;
        if (state.smartCritical && state.onGround && !state.jumpPressed && !state.inputJump) return true;
        if (state.mace && !state.smashReady) return false;
        if (!state.mace && state.cooldown <= 0.9F) return false;
        return state.fallDistance > 0.0 && !state.onGround && !state.climbing && !state.immobile
                && !state.riding && (preparing || !state.sprinting);
    }

    public static boolean prepareSprintReset(boolean readyNow, boolean onlyCritical, boolean falling,
                                             boolean water, boolean climbing, boolean immobile, boolean riding,
                                             boolean restrictedEffect, boolean prepareAimNextTick) {
        return readyNow || onlyCritical && falling && !water && !climbing && !immobile && !riding
                && !restrictedEffect && prepareAimNextTick;
    }

    public static boolean cooldownAllowed(boolean water, boolean mace, boolean sword, float progress,
                                          float swordThreshold, boolean smashed, boolean onGround,
                                          double velocityY, boolean smashReady, int tick, int lead, int nextAttackTick) {
        if (water) return progress >= 1.0F;
        if (mace) return !smashed && !onGround && velocityY < 0.0 && smashReady;
        return tick + lead >= nextAttackTick && progress >= (sword ? swordThreshold : 1.0F);
    }
}
