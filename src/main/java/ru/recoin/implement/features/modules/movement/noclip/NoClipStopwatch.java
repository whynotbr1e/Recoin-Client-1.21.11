package ru.recoin.implement.features.modules.movement.noclip;

public final class NoClipStopwatch {
    private long startedAt = System.currentTimeMillis();

    public void reset() {
        startedAt = System.currentTimeMillis();
    }

    public long elapsed() {
        return System.currentTimeMillis() - startedAt;
    }

    public boolean hasElapsed(long delay) {
        return elapsed() >= delay;
    }
}
