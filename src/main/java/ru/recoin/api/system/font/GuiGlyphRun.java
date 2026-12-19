package ru.recoin.api.system.font;

import java.util.Arrays;

/** Render-thread cache of scaled, single-line glyphs for labels that move with the camera. */
final class GuiGlyphRun {
    private static final int STRIDE = 6;

    static final class Cache {
        private final GuiGlyphRun[] slots = new GuiGlyphRun[512];

        void clear() {
            Arrays.fill(slots, null);
        }

        // Admit on the second use. Keep the arrays across collisions, but never a GUI snapshot.
        GuiGlyphRun lookup(Object atlas, String text, float size, int color) {
            int n = text.length();
            if (n < 4 || n > 96 || text.indexOf('\n') >= 0) return null;
            int hash = 31 * (31 * text.hashCode() + Float.hashCode(size)) + System.identityHashCode(atlas);
            int index = (hash ^ (hash >>> 16)) & (slots.length - 1);
            GuiGlyphRun run = slots[index];
            if (run == null) slots[index] = run = new GuiGlyphRun();
            if (run.atlas != atlas || run.size != size || run.color != color || !text.equals(run.text)) {
                run.atlas = atlas;
                run.text = text;
                run.size = size;
                run.color = color;
                run.ready = false;
                return null;
            }
            if (!run.ready) {
                run.count = 0;
                if (run.glyphs == null || run.glyphs.length < n) {
                    run.glyphs = new MsdfGlyph[n];
                    run.metrics = new float[n * STRIDE];
                    run.colors = new int[n];
                }
            }
            return run;
        }
    }

    private Object atlas;
    private String text;
    private float size;
    private int color;
    private int count;
    private MsdfGlyph[] glyphs;
    private float[] metrics;
    private int[] colors;
    boolean ready;
    float minX, minY, maxX, maxY;

    void append(MsdfGlyph glyph, float kerning, float advance, float scale, float yOffset, int tint) {
        int i = count * STRIDE;
        glyphs[count] = glyph;
        colors[count++] = tint;
        metrics[i] = kerning;
        metrics[i + 1] = advance;
        if (glyph != null) {
            metrics[i + 2] = glyph.xOffset * scale;
            metrics[i + 3] = yOffset;
            metrics[i + 4] = glyph.width * scale;
            metrics[i + 5] = glyph.height * scale;
        }
    }

    void emit(GuiGlyphBuffer output, float x, float y, float sx, float sy, float tx, float ty, float range) {
        minX = minY = Float.MAX_VALUE;
        maxX = maxY = -Float.MAX_VALUE;
        for (int j = 0, i = 0; j < count; j++, i += STRIDE) {
            MsdfGlyph glyph = glyphs[j];
            // Preserve each cursor addition and rounding. Translating a quad from the
            // previous frame would drift by a fraction of a pixel at some scales.
            if (glyph != null) {
                x += metrics[i];
                if (glyph.width > 0 && glyph.height > 0) {
                    float gx = x + metrics[i + 2], gy = y + metrics[i + 3];
                    float ax = gx * sx + tx, ay = gy * sy + ty;
                    float bx = (gx + metrics[i + 4]) * sx + tx, by = (gy + metrics[i + 5]) * sy + ty;
                    output.add(ax, ay, ax, by, bx, by, bx, ay,
                            glyph.u0, glyph.v0, glyph.u1, glyph.v1, colors[j], range);
                    float loX = Math.min(ax, bx), hiX = Math.max(ax, bx);
                    float loY = Math.min(ay, by), hiY = Math.max(ay, by);
                    if (loX < minX) minX = loX;
                    if (loY < minY) minY = loY;
                    if (hiX > maxX) maxX = hiX;
                    if (hiY > maxY) maxY = hiY;
                }
            }
            x += metrics[i + 1];
        }
    }
}
