package ru.recoin.common.util.render;

import java.util.Arrays;

/** Transient screen-space bounds for one ordered batch. No coordinate clipping. */
public final class ScreenRectIndex {
    private static final int LINEAR_LIMIT = 8;
    private float[] bounds = new float[64];
    private final long[] xBins = new long[64], yBins = new long[64];
    private long usedX, usedY;
    private int size;

    public boolean isEmpty() { return size == 0; }

    public void clear() {
        for (long bits = usedX; bits != 0; bits &= bits - 1) xBins[Long.numberOfTrailingZeros(bits)] = 0;
        for (long bits = usedY; bits != 0; bits &= bits - 1) yBins[Long.numberOfTrailingZeros(bits)] = 0;
        usedX = usedY = 0;
        size = 0;
    }

    private static long bins(float min, float max, int step) {
        int start = (int) Math.floor(min / (double) step);
        long span = (long) Math.floor(max / (double) step) - start;
        if (span < 0 || span >= 63) return -1L;
        return Long.rotateLeft((2L << span) - 1L, start);
    }

    private static long candidates(long[] index, long bits) {
        long result = 0;
        for (; bits != 0; bits &= bits - 1) result |= index[Long.numberOfTrailingZeros(bits)];
        return result;
    }

    public boolean overlaps(float left, float top, float right, float bottom) {
        if (size <= LINEAR_LIMIT) {
            for (int i = 0; i < size * 4; i += 4) {
                if (top < bounds[i + 3] && bottom > bounds[i + 1]
                        && left < bounds[i + 2] && right > bounds[i]) return true;
            }
            return false;
        }
        long rows = usedY & bins(top, bottom, 16);
        if (rows == 0) return false;
        long columns = usedX & bins(left, right, 32);
        if (columns == 0) return false;
        // Both coordinates and IDs wrap. Aliasing only adds candidates to the exact test.
        long hits = candidates(yBins, rows) & candidates(xBins, columns);
        for (; hits != 0; hits &= hits - 1) {
            for (int id = Long.numberOfTrailingZeros(hits); id < size; id += 64) {
                int i = id * 4;
                if (top < bounds[i + 3] && bottom > bounds[i + 1]
                        && left < bounds[i + 2] && right > bounds[i]) return true;
            }
        }
        return false;
    }

    public void add(float left, float top, float right, float bottom) {
        int i = size * 4;
        if (i == bounds.length) bounds = Arrays.copyOf(bounds, i * 2);
        bounds[i] = left;
        bounds[i + 1] = top;
        bounds[i + 2] = right;
        bounds[i + 3] = bottom;
        // Most HUD groups finish before a spatial index would pay for itself.
        if (++size <= LINEAR_LIMIT) return;
        if (size == LINEAR_LIMIT + 1) {
            for (int n = 0; n < LINEAR_LIMIT; n++) index(n);
        }
        index(size - 1);
    }

    private void index(int n) {
        int i = n * 4;
        float left = bounds[i], top = bounds[i + 1], right = bounds[i + 2], bottom = bounds[i + 3];
        long id = 1L << n;
        long x = bins(left, right, 32), y = bins(top, bottom, 16);
        usedX |= x;
        usedY |= y;
        for (; x != 0; x &= x - 1) xBins[Long.numberOfTrailingZeros(x)] |= id;
        for (; y != 0; y &= y - 1) yBins[Long.numberOfTrailingZeros(y)] |= id;
    }
}
