package ru.recoin.common.util.combat;

import lombok.experimental.UtilityClass;

import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

@UtilityClass
public class CombatRandom {
    public final Random RANDOM = new Random();

    public boolean randomBoolean() {
        return RANDOM.nextInt(2) == 1;
    }

    public float randomFloat(float min, float max) {
        return RANDOM.nextFloat(min, max);
    }

    public double randomDouble(double min, double max) {
        return RANDOM.nextDouble(min, max);
    }

    public int randomInt(int min, int max) {
        return RANDOM.nextInt(min, max);
    }

    public float randomLerp(float a, float b) {
        return (float) (b + RANDOM.nextFloat() * (a - b));
    }

    public float randomBetween(float a, float b) {
        float min = Math.min(a, b);
        float max = Math.max(a, b);
        return (float) ThreadLocalRandom.current().nextDouble(min, max);
    }

    public double randomBetween(double a, double b) {
        double min = Math.min(a, b);
        double max = Math.max(a, b);
        return ThreadLocalRandom.current().nextDouble(min, max);
    }
}
