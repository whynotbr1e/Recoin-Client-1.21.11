package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;

/** Render-thread only. Draw order predicts reuse, exact bytes decide it. */
final class StableUniformCache {
    private final Slot[] slots;
    private final int blockSize;
    private int cursor;
    private boolean promoted;

    StableUniformCache(int capacity, int blockSize) {
        slots = new Slot[capacity];
        this.blockSize = blockSize;
    }

    void beginFrame() {
        cursor = 0;
        promoted = false;
    }

    GpuBufferSlice lookup(ByteBuffer data) {
        if (cursor >= slots.length || data.remaining() > blockSize) return null;
        int index = cursor++;
        Slot slot = slots[index];
        if (slot == null) slots[index] = slot = new Slot();
        if (!data.equals(slot.bytes)) {
            slot.bytes.clear();
            slot.bytes.put(0, data, data.position(), data.remaining()).limit(data.remaining());
            slot.matches = 0;
            slot.close();
            return null;
        }
        // Avoid allocating GPU buffers for animated values or a whole menu in one frame.
        if (slot.slice == null) {
            if (promoted || ++slot.matches < 12) return null;
            promoted = true;
            ByteBuffer padded = slot.bytes.duplicate().clear();
            slot.slice = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:static_hud", GpuBuffer.USAGE_UNIFORM, padded).slice();
        }
        data.position(data.limit());
        return slot.slice;
    }

    void close() {
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null) slots[i].close();
            slots[i] = null;
        }
        beginFrame();
    }

    private final class Slot {
        final ByteBuffer bytes = ByteBuffer.allocateDirect(blockSize).limit(0);
        int matches;
        GpuBufferSlice slice;

        void close() {
            if (slice != null) {
                slice.buffer().close();
                slice = null;
            }
        }
    }
}
