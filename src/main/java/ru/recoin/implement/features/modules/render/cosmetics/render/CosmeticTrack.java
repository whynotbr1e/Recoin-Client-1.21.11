package ru.recoin.implement.features.modules.render.cosmetics.render;

import java.util.Arrays;
import java.util.Map;

/** Ordered once at load time. Callers immediately copy all three sampled components. */
final class CosmeticTrack {
    static final CosmeticTrack EMPTY = new CosmeticTrack(Map.of());
    private static final float[] ZERO = new float[3];
    private final float[] times;
    private final float[][] values;
    private final float[] scratch = new float[3];

    CosmeticTrack(Map<Float, float[]> source) {
        // The old linear scan compared times numerically, so signed zeroes
        // tie and the first map entry wins.
        if (source.containsKey(-0.0F) && source.containsKey(0.0F)) {
            Map<Float, float[]> unique = new java.util.HashMap<>();
            source.forEach((t, v) -> unique.putIfAbsent(t == 0.0F ? 0.0F : t, v));
            source = unique;
        }
        times = new float[source.size()];
        values = new float[source.size()][];
        int i = 0;
        for (float time : source.keySet()) times[i++] = time;
        Arrays.sort(times);
        for (int k = 0; k < times.length; k++) values[k] = source.get(times[k]);
    }

    boolean isEmpty() { return times.length == 0; }

    float[] sample(float time) {
        if (times.length == 0 || Float.isNaN(time)) return ZERO;
        int low = 0, high = times.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (times[mid] < time) low = mid + 1;
            else high = mid;
        }
        if (low == times.length || Float.isNaN(times[low])) return low == 0 ? ZERO : values[low - 1];
        if (low == 0 || times[low] == time) return values[low];
        float f = (time - times[low - 1]) / (times[low] - times[low - 1]);
        float[] a = values[low - 1], b = values[low];
        for (int axis = 0; axis < 3; axis++) scratch[axis] = a[axis] + f * (b[axis] - a[axis]);
        return scratch;
    }
}
