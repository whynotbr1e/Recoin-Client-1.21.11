package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.gl.DynamicUniformStorage;
import java.nio.ByteBuffer;

public final class EffectUniforms {
    private static DynamicUniformStorage<Upload> storage;
    private static long frame;

    static long frame() {
        return frame;
    }

    private static final StableUniformCache panels = new StableUniformCache(128, 256);

    static GpuBufferSlice writePanel(ByteBuffer data) {
        GpuBufferSlice cached = panels.lookup(data);
        return cached != null ? cached : write(data);
    }

    private EffectUniforms() {
    }

    public static GpuBufferSlice write(ByteBuffer data) {
        if (data.remaining() > 256) throw new IllegalArgumentException("Effect uniform block exceeds 256 bytes");
        if (storage == null) storage = new DynamicUniformStorage<>("recoin:effect_uniforms", 256, 256);
        return storage.write(new Upload(data));
    }

    public static void beginFrame() {
        frame++;
        panels.beginFrame();
        if (storage != null) storage.clear();
    }

    public static void close() {
        frame++;
        panels.close();
        if (storage != null) {
            storage.close();
            storage = null;
        }
    }

    private static final class Upload implements DynamicUniformStorage.Uploadable {
        private final ByteBuffer source;

        private Upload(ByteBuffer source) {
            this.source = source;
        }

        @Override
        public void write(ByteBuffer target) {
            target.put(source);
        }
    }
}
