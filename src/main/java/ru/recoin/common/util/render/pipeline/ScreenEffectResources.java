package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.gl.Framebuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/** Render-thread resources owned by one full-screen effect. */
final class ScreenEffectResources implements AutoCloseable {
    // Only for synchronous passes that overwrite the whole RGBA8 copy and submit
    // their draw before another effect starts. Never share a retained history image.
    private static final Map<Long, ColorCopy> copies = new HashMap<>();
    private ColorCopy copy;

    static final class ColorCopy {
        final long key;
        final GpuTexture texture;
        final GpuTextureView view;
        int owners;

        static ColorCopy acquire(int width, int height) {
            long key = ((long) width << 32) | (height & 0xFFFFFFFFL);
            ColorCopy copy = copies.computeIfAbsent(key, k -> new ColorCopy(k, width, height));
            copy.owners++;
            return copy;
        }

        void release() {
            if (--owners != 0) return;
            copies.remove(key);
            view.close();
            texture.close();
        }

        private ColorCopy(long key, int width, int height) {
            this.key = key;
            texture = RenderSystem.getDevice().createTexture(() -> "recoin:screen_copy",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT
                            | GpuTexture.USAGE_COPY_SRC, TextureFormat.RGBA8, width, height, 1, 1);
            try {
                view = RenderSystem.getDevice().createTextureView(texture);
            } catch (RuntimeException | Error failure) {
                texture.close();
                throw failure;
            }
        }
    }

    private final String label;
    private final int uniformBytes;
    ByteBuffer data;
    GpuBuffer uniform;
    GpuBuffer vertex;
    GpuTexture color;
    GpuTextureView colorView;
    GpuTexture depth;
    GpuTextureView depthView;

    ScreenEffectResources(String label, int uniformBytes) {
        this.label = label;
        this.uniformBytes = uniformBytes;
    }

    // Borrow only for a color-only pass. Never bind a sampled texture as a depth target.
    static GpuTextureView sampleableDepth(Framebuffer framebuffer) {
        GpuTexture source = framebuffer.getDepthAttachment();
        if (source == null || source.getFormat() != TextureFormat.DEPTH32
                || (source.usage() & GpuTexture.USAGE_TEXTURE_BINDING) == 0) return null;
        GpuTextureView view = framebuffer.getDepthAttachmentView();
        return view != null && view.getWidth(0) == framebuffer.textureWidth
                && view.getHeight(0) == framebuffer.textureHeight ? view : null;
    }

    void prepare(int width, int height) {
        prepare(width, height, false);
    }

    void prepare(int width, int height, boolean copyDepth) {
        if (colorView != null && colorView.getWidth(0) == width && colorView.getHeight(0) == height
                && (depthView != null) == copyDepth) return;
        try {
            if (data == null) {
                data = MemoryUtil.memAlloc(uniformBytes);
                uniform = RenderSystem.getDevice().createBuffer(() -> label + "_uniform",
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, uniformBytes);
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    vertex = RenderSystem.getDevice().createBuffer(() -> label + "_vertex", GpuBuffer.USAGE_VERTEX, stack.calloc(4));
                }
            }
            closeTextures();
            copy = ColorCopy.acquire(width, height);
            color = copy.texture;
            colorView = copy.view;
            if (copyDepth) {
                depth = RenderSystem.getDevice().createTexture(() -> label + "_depth",
                        GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.DEPTH32, width, height, 1, 1);
                depthView = RenderSystem.getDevice().createTextureView(depth);
            }
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    private void closeTextures() {
        if (depthView != null) depthView.close();

        if (depth != null) depth.close();
        if (copy != null) copy.release();
        copy = null;
        depthView = null;
        colorView = null;
        depth = null;
        color = null;
    }

    @Override
    public void close() {
        closeTextures();
        if (vertex != null) vertex.close();
        if (uniform != null) uniform.close();
        if (data != null) MemoryUtil.memFree(data);
        vertex = null;
        uniform = null;
        data = null;
    }
}
