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

/** Render-thread resources owned by one full-screen effect. */
final class ScreenEffectResources implements AutoCloseable {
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
            color = RenderSystem.getDevice().createTexture(() -> label + "_copy",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, width, height, 1, 1);
            colorView = RenderSystem.getDevice().createTextureView(color);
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
        if (colorView != null) colorView.close();
        if (depth != null) depth.close();
        if (color != null) color.close();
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
