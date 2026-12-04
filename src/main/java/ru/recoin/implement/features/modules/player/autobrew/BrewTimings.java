package ru.recoin.implement.features.modules.player.autobrew;

import java.util.concurrent.ThreadLocalRandom;

public final class BrewTimings {
    private BrewTimings() {
    }

    private static long bell(long base, double spread) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        return base + Math.round((random.nextDouble() + random.nextDouble()) * 0.5 * spread);
    }

    public static long clickDelay() {
        long delay = bell(80L, 120.0);
        if (ThreadLocalRandom.current().nextDouble() < 0.04) delay += 150L + ThreadLocalRandom.current().nextInt(301);
        return delay;
    }

    public static long jobClickDelay() {
        return bell(70L, 80.0);
    }

    public static long screenSettle() {
        return bell(110L, 180.0);
    }

    public static long inventoryCloseDelay(long seed) {
        return 100L + Math.floorMod(seed * -7046029254386353131L >>> 23, 81L);
    }

    public static long inventoryAutoClose(long seed) {
        return 250L + Math.floorMod(seed * -7046029254386353131L >>> 17, 451L);
    }
}
