package celestial.core;

import java.awt.Color;

public final class ColorHelper {
    private ColorHelper() {}

    public static int rgba(int r, int g, int b, int a) {
        return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    public static int withAlpha(int argb, int alpha) {
        return (argb & 0x00FFFFFF) | ((clamp(alpha, 0, 255) & 0xFF) << 24);
    }

    public static int withAlpha(int argb, float alpha) {
        return withAlpha(argb, (int) (clamp(alpha, 0f, 1f) * 255f));
    }

    public static int red(int argb) {
        return (argb >> 16) & 0xFF;
    }

    public static int green(int argb) {
        return (argb >> 8) & 0xFF;
    }

    public static int blue(int argb) {
        return argb & 0xFF;
    }

    public static int alpha(int argb) {
        return (argb >>> 24) & 0xFF;
    }

    public static int interpolate(int c1, int c2, float t) {
        t = clamp(t, 0f, 1f);
        int a = (int) (alpha(c1) + (alpha(c2) - alpha(c1)) * t);
        int r = (int) (red(c1) + (red(c2) - red(c1)) * t);
        int g = (int) (green(c1) + (green(c2) - green(c1)) * t);
        int b = (int) (blue(c1) + (blue(c2) - blue(c1)) * t);
        return rgba(r, g, b, a);
    }

    public static int gradient(int c1, int c2, int speedMs, int indexOffset) {
        double phase = ((System.currentTimeMillis() + indexOffset * 120L) % speedMs) / (double) speedMs;
        float t = (float) (0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0));
        return interpolate(c1, c2, t);
    }

    public static int rainbow(int speedMs, int offset, float saturation, float brightness) {
        float hue = ((System.currentTimeMillis() + offset * 90L) % speedMs) / (float) speedMs;
        return 0xFF000000 | (Color.HSBtoRGB(hue, saturation, brightness) & 0x00FFFFFF);
    }

    public static float[] toRgbaFloats(int argb) {
        return new float[]{
                red(argb) / 255f,
                green(argb) / 255f,
                blue(argb) / 255f,
                alpha(argb) / 255f
        };
    }

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    public static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
