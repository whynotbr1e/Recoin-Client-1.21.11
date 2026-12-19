package ru.recoin.common.util.render;

import java.util.AbstractList;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.function.ToLongFunction;

/** Append-only ring with indexed reads for strip rendering. Never evicts a live sample. */
public final class TimedHistory<T> extends AbstractList<T> implements RandomAccess {
    private final ToLongFunction<T> deadline;
    private Object[] data = new Object[16];
    private int first, count;
    private boolean ordered = true;

    public TimedHistory(ToLongFunction<T> deadline) {
        this.deadline = deadline;
    }

    private int slot(int index) { return (first + index) & (data.length - 1); }

    @Override public int size() { return count; }

    @SuppressWarnings("unchecked")
    @Override public T get(int index) {
        return (T) data[slot(Objects.checkIndex(index, count))];
    }

    @Override public boolean add(T value) {
        if (count != 0 && deadline.applyAsLong(value) < deadline.applyAsLong(get(count - 1))) ordered = false;
        if (count == data.length) {
            Object[] next = new Object[count * 2];
            System.arraycopy(data, first, next, 0, count - first);
            System.arraycopy(data, 0, next, count - first, first);
            data = next;
            first = 0;
        }
        data[slot(count++)] = value;
        modCount++;
        return true;
    }

    public void expire(long now) {
        int initial = count;
        while (count > 0 && deadline.applyAsLong(get(0)) <= now) {
            data[first] = null;
            first = slot(1);
            count--;
        }
        // Shortening the lifetime while moving can expire newer entries first.
        if (!ordered) {
            long last = Long.MIN_VALUE;
            ordered = true;
            int live = 0;
            for (int i = 0; i < count; i++) {
                T value = get(i);
                long end = deadline.applyAsLong(value);
                if (end <= now) continue;
                if (end < last) ordered = false;
                last = end;
                data[slot(live++)] = value;
            }
            while (count > live) data[slot(--count)] = null;
        }
        if (initial != count) modCount++;
    }

    @Override public void clear() {
        while (count > 0) data[slot(--count)] = null;
        first = 0;
        ordered = true;
        modCount++;
    }
}
