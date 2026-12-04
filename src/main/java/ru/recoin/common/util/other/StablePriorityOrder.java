package ru.recoin.common.util.other;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

public final class StablePriorityOrder<T> {
    private record Snapshot<T>(Object owner, List<T> source, List<T> ordered) {
        boolean matches(Object owner, List<T> values) {
            if (this.owner != owner || source.size() != values.size()) return false;
            for (int i = 0; i < source.size(); i++) if (source.get(i) != values.get(i)) return false;
            return true;
        }
    }

    private final Comparator<T> comparator;
    private volatile Snapshot<T> snapshot;

    public StablePriorityOrder(ToIntFunction<T> priority) {
        comparator = Comparator.comparingInt(priority);
    }

    public List<T> get(Object owner, List<T> values) {
        Snapshot<T> current = snapshot;
        if (current != null && current.matches(owner, values)) return current.ordered();
        List<T> source = List.copyOf(values);
        List<T> ordered = new ArrayList<>(source);
        ordered.sort(comparator);
        current = new Snapshot<>(owner, source, List.copyOf(ordered));
        snapshot = current;
        return current.ordered();
    }

    public void clear() {
        snapshot = null;
    }
}
