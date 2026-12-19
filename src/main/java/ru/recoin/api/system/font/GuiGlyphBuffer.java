package ru.recoin.api.system.font;

import java.nio.ByteBuffer;
import java.util.Arrays;

public final class GuiGlyphBuffer {
    private static final int STRIDE = 14;
    private int[] data;
    private int size;
    private ByteBuffer packed;
    private boolean packedValid;

    public GuiGlyphBuffer() { this(16); }

    public GuiGlyphBuffer(int capacity) { data = new int[capacity * STRIDE]; }

    public GuiGlyphBuffer(GuiGlyphBuffer source) {
        size = source.size;
        data = Arrays.copyOf(source.data, size * STRIDE);
    }

    /** A GUI state owns its snapshots until all of its layers have been cleared. */
    public interface SnapshotOwner {
        GuiGlyphBuffer recoin$snapshotGlyphs(GuiGlyphBuffer source);
    }

    public static final class SnapshotPool {
        // At most 448 KiB of glyphs and 896 KiB of lazily packed vertices.
        private static final int MAX_GLYPHS = 8192;
        private final GuiGlyphBuffer[][] bins = new GuiGlyphBuffer[10][];
        private final int[] used = new int[bins.length];
        private int retained;

        public GuiGlyphBuffer snapshot(GuiGlyphBuffer source) {
            int bin = 30 - Integer.numberOfLeadingZeros(Math.max(4, source.size) - 1);
            if (bin >= bins.length) return new GuiGlyphBuffer(source);
            int index = used[bin];
            GuiGlyphBuffer[] buffers = bins[bin];
            if (buffers == null || index == buffers.length || buffers[index] == null) {
                int capacity = 4 << bin;
                if (retained + capacity > MAX_GLYPHS) return new GuiGlyphBuffer(source);
                if (buffers == null) bins[bin] = buffers = new GuiGlyphBuffer[4];
                else if (index == buffers.length) bins[bin] = buffers = Arrays.copyOf(buffers, index * 2);
                buffers[index] = new GuiGlyphBuffer(capacity);
                retained += capacity;
            }
            used[bin]++;
            GuiGlyphBuffer copy = buffers[index];
            // Compare all raw fields, including position, UV, tint and MSDF range.
            int words = source.size * STRIDE;
            if (source.size >= 8 && copy.size == source.size
                    && Arrays.equals(copy.data, 0, words, source.data, 0, words)) {
                if (!copy.packedValid) {
                    if (copy.packed == null) {
                        copy.packed = ByteBuffer.allocate((4 << bin) * 4 * VERTEX_BYTES)
                                .order(java.nio.ByteOrder.LITTLE_ENDIAN);
                    }
                    copy.writeVertices(copy.packed.clear(), 0, source.size);
                    copy.packedValid = true;
                }
                return copy;
            }
            copy.clear();
            copy.addAll(source);
            return copy;
        }

        public void reset() {
            Arrays.fill(used, 0);
        }
    }

    public int size() { return size; }

    public boolean isEmpty() { return size == 0; }

    public void clear() {
        size = 0;
        packedValid = false;
    }

    public float value(int glyph, int component) {
        return Float.intBitsToFloat(data[glyph * STRIDE + component]);
    }

    public int color(int glyph) { return data[glyph * STRIDE + 12]; }

    // POSITION_TEXTURE_COLOR_LIGHT, four vertices per glyph in GUI winding order.
    public static final int VERTEX_BYTES = 28;

    public void writeVertices(ByteBuffer target, int first, int count) {
        java.util.Objects.checkFromIndexSize(first, count, size);
        if (packedValid && target.order() == packed.order()) {
            target.put(packed.array(), first * 4 * VERTEX_BYTES, count * 4 * VERTEX_BYTES);
            return;
        }
        for (int i = first * STRIDE, end = (first + count) * STRIDE; i < end; i += STRIDE) {
            int rgba = Integer.reverseBytes(Integer.rotateLeft(data[i + 12], 8));
            int range = Math.round(Float.intBitsToFloat(data[i + 13]) * 100.0F) & 0xffff;
            vertex(target, i, data[i + 8], data[i + 9], rgba, range);
            vertex(target, i + 2, data[i + 8], data[i + 11], rgba, range | 2 << 16);
            vertex(target, i + 4, data[i + 10], data[i + 11], rgba, range | 3 << 16);
            vertex(target, i + 6, data[i + 10], data[i + 9], rgba, range | 1 << 16);
        }
    }

    private void vertex(ByteBuffer target, int xy, int u, int v, int rgba, int light) {
        target.putInt(data[xy]).putInt(data[xy + 1]).putInt(0)
                .putInt(u).putInt(v).putInt(rgba).putInt(light);
    }

    private void ensure(int count) {
        packedValid = false;
        int required = count * STRIDE;
        if (required > data.length) data = Arrays.copyOf(data, Math.max(required, data.length + Math.max(STRIDE, data.length / 2)));
    }

    public void add(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
                    float u0, float v0, float u1, float v1, int color, float range) {
        ensure(size + 1);
        int offset = size++ * STRIDE;
        data[offset] = Float.floatToRawIntBits(x0);
        data[offset + 1] = Float.floatToRawIntBits(y0);
        data[offset + 2] = Float.floatToRawIntBits(x1);
        data[offset + 3] = Float.floatToRawIntBits(y1);
        data[offset + 4] = Float.floatToRawIntBits(x2);
        data[offset + 5] = Float.floatToRawIntBits(y2);
        data[offset + 6] = Float.floatToRawIntBits(x3);
        data[offset + 7] = Float.floatToRawIntBits(y3);
        data[offset + 8] = Float.floatToRawIntBits(u0);
        data[offset + 9] = Float.floatToRawIntBits(v0);
        data[offset + 10] = Float.floatToRawIntBits(u1);
        data[offset + 11] = Float.floatToRawIntBits(v1);
        data[offset + 12] = color;
        data[offset + 13] = Float.floatToRawIntBits(range);
    }

    public void addAll(GuiGlyphBuffer source) {
        int count = source.size;
        ensure(size + count);
        System.arraycopy(source.data, 0, data, size * STRIDE, count * STRIDE);
        size += count;
    }

    private void append(GuiGlyphBuffer source, int index) {
        ensure(size + 1);
        System.arraycopy(source.data, index * STRIDE, data, size++ * STRIDE, STRIDE);
    }

    public void addOutside(GuiGlyphBuffer source, int index, float maskX, float maskY, float maskWidth, float maskHeight) {
        float x0 = source.value(index, 0), y0 = source.value(index, 1);
        float x1 = source.value(index, 2), y1 = source.value(index, 3);
        float x3 = source.value(index, 6), y3 = source.value(index, 7);
        if (Math.abs(x0 - x1) > 0.001F || Math.abs(y0 - y3) > 0.001F || x3 <= x0 || y1 <= y0) {
            append(source, index);
            return;
        }
        float left = Math.max(x0, maskX), top = Math.max(y0, maskY);
        float right = Math.min(x3, maskX + maskWidth), bottom = Math.min(y1, maskY + maskHeight);
        if (left >= right || top >= bottom) {
            append(source, index);
            return;
        }
        fragment(source, index, x0, y0, x3, top);
        fragment(source, index, x0, bottom, x3, y1);
        fragment(source, index, x0, top, left, bottom);
        fragment(source, index, right, top, x3, bottom);
    }

    private void fragment(GuiGlyphBuffer source, int index, float left, float top, float right, float bottom) {
        if (left >= right || top >= bottom) return;
        float x0 = source.value(index, 0), y0 = source.value(index, 1);
        float width = source.value(index, 6) - x0, height = source.value(index, 3) - y0;
        float sourceU0 = source.value(index, 8), sourceV0 = source.value(index, 9);
        float sourceU1 = source.value(index, 10), sourceV1 = source.value(index, 11);
        float u0 = sourceU0 + (sourceU1 - sourceU0) * (left - x0) / width;
        float u1 = sourceU0 + (sourceU1 - sourceU0) * (right - x0) / width;
        float v0 = sourceV0 + (sourceV1 - sourceV0) * (top - y0) / height;
        float v1 = sourceV0 + (sourceV1 - sourceV0) * (bottom - y0) / height;
        add(left, top, left, bottom, right, bottom, right, top, u0, v0, u1, v1, source.color(index), source.value(index, 13));
    }
}
