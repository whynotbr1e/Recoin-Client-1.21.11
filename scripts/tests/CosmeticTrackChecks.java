package ru.recoin.implement.features.modules.render.cosmetics.render;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public final class CosmeticTrackChecks {
    private static float[] reference(Map<Float, float[]> frames, float time) {
        Float prev = null, next = null;
        for (float t : frames.keySet()) {
            if (t <= time && (prev == null || t > prev)) prev = t;
            if (t >= time && (next == null || t < next)) next = t;
        }
        if (prev == null) return next == null ? new float[3] : frames.get(next);
        float[] a = frames.get(prev);
        if (next == null || prev.equals(next)) return a;
        float[] b = frames.get(next);
        float f = (time - prev) / (next - prev);
        float[] out = new float[3];
        for (int i = 0; i < 3; i++) out[i] = a[i] + f * (b[i] - a[i]);
        return out;
    }

    public static void main(String[] args) {
        Random rng = new Random(194);
        for (int n = 0; n < 1000; n++) {
            Map<Float, float[]> frames = new HashMap<>();
            for (int i = 0; i < n % 93; i++) {
                frames.put(rng.nextInt(120) * 0.25F, new float[]{rng.nextFloat(), rng.nextFloat(), rng.nextFloat()});
            }
            if (n % 7 == 1) frames.put(-0.0F, new float[]{1, 2, 3});
            CosmeticTrack track = new CosmeticTrack(frames);
            for (int i = 0; i < 160; i++) {
                float t = i < 120 ? i * 0.25F : rng.nextFloat() * 40 - 5;
                if (!Arrays.equals(reference(frames, t), track.sample(t))) throw new AssertionError(n + " at " + t);
            }
        }
        System.out.println("OK 160000 keyframe samples");
    }
}
