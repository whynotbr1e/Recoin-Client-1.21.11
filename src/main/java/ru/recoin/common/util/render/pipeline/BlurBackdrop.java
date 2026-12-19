package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.gl.Framebuffer;
import ru.recoin.common.util.render.HudLayer;

/** One backdrop per blur pipeline. A separate HUD layer leaves the scene read-only. */
final class BlurBackdrop implements AutoCloseable {
    private final String label;
    private GpuTexture copy;
    private GpuTextureView owned;

    BlurBackdrop(String label) {
        this.label = label;
    }

    GpuTextureView prepare(CommandEncoder encoder, Framebuffer target, GpuTextureView previous) {
        Framebuffer source = HudLayer.source(target);
        int width = target.textureWidth, height = target.textureHeight;
        GpuTexture color = source.getColorAttachment();
        if (source != target && source.textureWidth == width && source.textureHeight == height
                && color != null && color != target.getColorAttachment() && color.getFormat() == TextureFormat.RGBA8
                && color.getMipLevels() == 1 && (color.usage() & GpuTexture.USAGE_TEXTURE_BINDING) != 0) {
            GpuTextureView scene = source.getColorAttachmentView();
            if (scene != null && !scene.isClosed() && scene.getWidth(0) == width && scene.getHeight(0) == height)
                return scene;
        }

        // Direct rendering needs a real snapshot to exclude previously drawn panels.
        if (owned == null || owned.getWidth(0) != width || owned.getHeight(0) != height) {
            close();
            copy = RenderSystem.getDevice().createTexture(() -> label,
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RGBA8, width, height, 1, 1);
            try {
                owned = RenderSystem.getDevice().createTextureView(copy);
            } catch (RuntimeException | Error failure) {
                close();
                throw failure;
            }
        }
        if (previous != owned) encoder.copyTextureToTexture(color, copy, 0, 0, 0, 0, 0, width, height);
        return owned;
    }

    @Override public void close() {
        if (owned != null) owned.close();
        if (copy != null) copy.close();
        owned = null;
        copy = null;
    }
}
