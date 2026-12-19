package ru.recoin.api.system.font;

import java.util.Random;

/** Standalone JDK 21 check with GuiGlyphRun, GuiGlyphBuffer and MsdfGlyph. */
public final class GuiGlyphRunChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Unexpected glyph cache result");
    }

    private static void equal(float a, float b) {
        if (Float.floatToRawIntBits(a) != Float.floatToRawIntBits(b))
            throw new AssertionError(a + " != " + b);
    }

    public static void main(String[] args) {
        Random random = new Random(20261219);
        GuiGlyphRun.Cache cache = new GuiGlyphRun.Cache();
        Object atlas = new Object();
        // Rejected strings must still miss on subsequent frames.
        for (int i = 0; i < 3; i++) {
            check(cache.lookup(atlas, "test\nline", 11, 0) == null);
            check(cache.lookup(atlas, "a".repeat(97), 11, 0) == null);
            check(cache.lookup(atlas, "abc", 11, 0) == null);
        }
        check(cache.lookup(atlas, "test", 11, 0) == null);
        check(cache.lookup(atlas, "test", 11, 0) != null);
        check(cache.lookup(atlas, "test", 11, 1) == null);
        check(cache.lookup(atlas, "test", 12, 1) == null);
        check(cache.lookup(new Object(), "test", 12, 1) == null);
        // Same Java hash must not alias a different label.
        check(cache.lookup(atlas, "AaAa", 11, 0) == null);
        GuiGlyphRun collision = cache.lookup(atlas, "AaAa", 11, 0);
        check(collision != null);
        collision.ready = true;
        check(cache.lookup(atlas, "BBBB", 11, 0) == null);
        check(!cache.lookup(atlas, "BBBB", 11, 0).ready);
        cache.clear();
        check(cache.lookup(atlas, "BBBB", 11, 0) == null);

        GuiGlyphBuffer actual = new GuiGlyphBuffer();
        int checked = 0;
        for (int test = 0; test < 2000; test++) {
            int n = 4 + random.nextInt(93);
            float size = 4 + random.nextFloat() * 33, scale = size / 32.0F;
            int color = random.nextInt();
            String text = "ф".repeat(n);
            if (cache.lookup(atlas, text, size, color) != null) throw new AssertionError();
            GuiGlyphRun run = cache.lookup(atlas, text, size, color);
            MsdfGlyph[] glyphs = new MsdfGlyph[n];
            float[] kern = new float[n];
            int[] tint = new int[n];
            for (int i = 0; i < n; i++) {
                if (i % 9 == 0) {
                    run.append(null, 0, size * 0.5F, scale, 0, color);
                    continue;
                }
                MsdfGlyph g = glyphs[i] = new MsdfGlyph(i, random.nextFloat(), random.nextFloat(),
                        i % 7 == 0 ? 0 : random.nextFloat() * 36, random.nextFloat() * 27,
                        random.nextFloat() - 0.5F, random.nextFloat() * 10, random.nextFloat() * 15, 512, 512);
                kern[i] = random.nextFloat() - 0.5F;
                tint[i] = random.nextInt();
                run.append(g, kern[i] * scale, g.xAdvance * scale, scale,
                        g.yOffset * scale + (i % 5 == 0 ? size * 0.35F : 0), tint[i]);
            }
            run.ready = true;
            for (int frame = 0; frame < 20; frame++) {
                if (cache.lookup(atlas, text, size, color) != run) throw new AssertionError();
                float x = random.nextFloat() * 4096 - 512, y = random.nextFloat() * 2048 - 512;
                float sx = random.nextFloat() * 4 - 1, sy = random.nextFloat() * 4 - 1;
                float tx = random.nextFloat() * 8192 - 4096, ty = random.nextFloat() * 4096 - 2048;
                actual.clear();
                run.emit(actual, x, y, sx, sy, tx, ty, 4.5F);
                float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
                float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
                int j = 0;
                for (int i = 0; i < n; i++) {
                    MsdfGlyph g = glyphs[i];
                    if (g == null) {
                        x += size * 0.5F;
                        continue;
                    }
                    x += kern[i] * scale;
                    float yOffset = g.yOffset * scale + (i % 5 == 0 ? size * 0.35F : 0);
                    if (g.width > 0 && g.height > 0) {
                        float gx = x + g.xOffset * scale, gy = y + yOffset;
                        float ax = gx * sx + tx, ay = gy * sy + ty;
                        float bx = (gx + g.width * scale) * sx + tx, by = (gy + g.height * scale) * sy + ty;
                        float[] expected = {ax, ay, ax, by, bx, by, bx, ay, g.u0, g.v0, g.u1, g.v1};
                        for (int k = 0; k < expected.length; k++) equal(actual.value(j, k), expected[k]);
                        if (actual.color(j) != tint[i]) throw new AssertionError();
                        equal(actual.value(j++, 13), 4.5F);
                        minX = Math.min(minX, Math.min(ax, bx));
                        minY = Math.min(minY, Math.min(ay, by));
                        maxX = Math.max(maxX, Math.max(ax, bx));
                        maxY = Math.max(maxY, Math.max(ay, by));
                    }
                    x += g.xAdvance * scale;
                }
                if (actual.size() != j) throw new AssertionError();
                equal(run.minX, minX);
                equal(run.minY, minY);
                equal(run.maxX, maxX);
                equal(run.maxY, maxY);
                checked += j;
            }
        }
        System.out.println("OK " + checked + " moving glyphs and 40000 bounds");
    }
}
