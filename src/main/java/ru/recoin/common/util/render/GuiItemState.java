package ru.recoin.common.util.render;

import net.minecraft.client.render.item.KeyedItemRenderState;

import java.util.ArrayList;

/** Reuse the mesh layers, never an atlas key that a previous draw may still reference. */
public final class GuiItemState extends KeyedItemRenderState {
    private ArrayList<Object> key;

    @Override
    public void clear() {
        super.clear();
        key = null;
    }

    @Override
    public void addModelKey(Object part) {
        if (key == null) key = new ArrayList<>(4);
        key.add(part);
    }

    @Override
    public Object getModelKey() {
        return key == null ? java.util.List.of() : key;
    }

    public interface Owner {
        KeyedItemRenderState recoin$borrowItemState();
    }

    /** One slot per queued item. Reset only after the owning GUI state is cleared. */
    public static final class Pool {
        private final GuiItemState[] slots = new GuiItemState[96];
        private int used;

        public KeyedItemRenderState borrow() {
            if (used == slots.length) return new KeyedItemRenderState();
            if (slots[used] == null) slots[used] = new GuiItemState();
            return slots[used++];
        }

        public void reset() {
            used = 0;
        }
    }
}
