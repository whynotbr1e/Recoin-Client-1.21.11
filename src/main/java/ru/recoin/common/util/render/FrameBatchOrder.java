package ru.recoin.common.util.render;

import java.util.Arrays;

final class FrameBatchOrder {
    private int[] first = new int[16];
    private int[] last = new int[16];
    private int[] next = new int[64];
    private int groupCount;
    private int itemCount;

    void reset() {
        groupCount = 0;
        itemCount = 0;
    }

    int groupCount() {
        return groupCount;
    }

    void append(int group) {
        int item = itemCount++;
        if (item == next.length) next = Arrays.copyOf(next, next.length * 2);
        next[item] = -1;
        if (group == groupCount) {
            if (groupCount == first.length) {
                first = Arrays.copyOf(first, first.length * 2);
                last = Arrays.copyOf(last, last.length * 2);
            }
            first[group] = item;
            groupCount++;
        } else {
            next[last[group]] = item;
        }
        last[group] = item;
    }

    int first(int group) {
        return first[group];
    }

    int next(int item) {
        return next[item];
    }
}
