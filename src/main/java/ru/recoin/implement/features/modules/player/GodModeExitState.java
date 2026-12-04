package ru.recoin.implement.features.modules.player;

final class GodModeExitState {
    private static final long USE_TIMEOUT = 10_000_000_000L;
    private static final long TELEPORT_TIMEOUT = 5_000_000_000L;

    private boolean waiting;
    private boolean usingChorus;
    private boolean consumed;
    private long useStartedAt;
    private long consumedAt;

    boolean isWaiting() {
        return waiting;
    }

    void request() {
        waiting = true;
        resetUse();
    }

    void resume() {
        waiting = false;
        resetUse();
    }

    void startUse(boolean chorus, long now) {
        if (!waiting) return;
        resetUse();
        usingChorus = chorus;
        useStartedAt = now;
    }

    void cancelUse() {
        if (!consumed) resetUse();
    }

    boolean confirmConsumption(long now) {
        if (!waiting || !usingChorus || now - useStartedAt > USE_TIMEOUT) return false;
        usingChorus = false;
        consumed = true;
        consumedAt = now;
        return true;
    }

    boolean acceptsTeleport(long now, boolean changedPosition) {
        return waiting && consumed && changedPosition && now - consumedAt <= TELEPORT_TIMEOUT;
    }

    private void resetUse() {
        usingChorus = false;
        consumed = false;
    }
}
