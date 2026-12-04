package ru.recoin.common.util.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;

public final class FrameBatchOrderChecks {
    public static void main(String[] args) {
        FrameBatchOrder order = new FrameBatchOrder();
        Random random = new Random(7013);
        int itemsChecked = 0;
        for (int frame = 0; frame < 512; frame++) {
            order.reset();
            HashMap<Integer, Integer> groups = new HashMap<>();
            LinkedHashMap<Integer, List<Integer>> expected = new LinkedHashMap<>();
            int size = frame % 8 == 0 ? 0 : random.nextInt(1025);
            int distinct = frame % 4 == 0 ? 1 : random.nextInt(1024) + 1;
            for (int item = 0; item < size; item++) {
                int key = random.nextInt(distinct);
                int group = groups.computeIfAbsent(key, unused -> order.groupCount());
                order.append(group);
                expected.computeIfAbsent(key, unused -> new ArrayList<>()).add(item);
            }
            if (order.groupCount() != expected.size()) throw new AssertionError("Group count at frame " + frame);
            int group = 0;
            for (List<Integer> items : expected.values()) {
                int index = order.first(group++);
                for (int item : items) {
                    if (index != item) throw new AssertionError("Item order at frame " + frame);
                    index = order.next(index);
                    itemsChecked++;
                }
                if (index != -1) throw new AssertionError("Unterminated group at frame " + frame);
            }
        }
        System.out.println("FrameBatchOrder: " + itemsChecked + " submitted items kept their render order");
    }
}
