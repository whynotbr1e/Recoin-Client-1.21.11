package ru.recoin.implement.features.modules.player.autobrew;

import java.util.function.LongSupplier;

public class BrewTimer {
    private long start;
    private long rolled;

    public BrewTimer() {
        reset();
    }

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    public void reset() {
        start = now();
        rolled = 0L;
    }

    public long elapsed() {
        return now() - start;
    }

    public boolean passed(LongSupplier delay) {
        if (rolled == 0L) rolled = Math.max(1L, delay.getAsLong());
        return now() - start > rolled;
    }

    public boolean passed(LongSupplier delay, boolean reset) {
        if (!passed(delay)) return false;
        if (reset) reset();
        return true;
    }

    public boolean passed(double ms, boolean reset) {
        if (now() - start > ms) {
            if (reset) reset();
            return true;
        }
        return false;
    }
}
