package ru.recoin.common.util.render;

public final class RectBatchGate {
    private static Runnable pending;

    private RectBatchGate() {
    }

    public static void mark(Runnable flush) {
        pending = flush;
    }

    public static void clear() {
        pending = null;
    }

    public static void flush() {
        Runnable flush = pending;
        if (flush != null) {
            pending = null;
            flush.run();
        }
    }
}
