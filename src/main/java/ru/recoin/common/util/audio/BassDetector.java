package ru.recoin.common.util.audio;

public final class BassDetector {
    private static final float CUTOFF_HZ = 140.0F;
    private static final float WINDOW_SECONDS = 0.02F;
    private static final float AVERAGE_SECONDS = 2.5F;
    private static final float SILENCE = 0.012F;
    private static final float TRIGGER_RATIO = 1.2F;
    private static final float RANGE_RATIO = 1.0F;

    private final float alpha;
    private final int window;
    private final float averageFactor;
    private float first;
    private float second;
    private float energy;
    private int filled;
    private float average;
    private volatile float level;

    public BassDetector(int sampleRate) {
        alpha = 1.0F - (float) Math.exp(-2.0D * Math.PI * CUTOFF_HZ / sampleRate);
        window = Math.max(1, Math.round(sampleRate * WINDOW_SECONDS));
        averageFactor = 1.0F - (float) Math.exp(-WINDOW_SECONDS / AVERAGE_SECONDS);
    }

    public void accept(float sample) {
        first += (sample - first) * alpha;
        second += (first - second) * alpha;
        energy += second * second;
        if (++filled < window) return;
        float rms = (float) Math.sqrt(energy / filled);
        energy = 0.0F;
        filled = 0;
        average += (rms - average) * averageFactor;
        if (rms < SILENCE) {
            level = 0.0F;
            return;
        }
        float reference = Math.max(average, SILENCE);
        float value = (rms - reference * TRIGGER_RATIO) / (reference * RANGE_RATIO);
        level = Math.max(0.0F, Math.min(1.0F, value));
    }

    public void silence() {
        level = 0.0F;
    }

    public float level() {
        return level;
    }
}
