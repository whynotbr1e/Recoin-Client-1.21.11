package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.gl.Framebuffer;

/**
 * Render-thread only, for adjacent full-screen passes with no discard or destination reads.
 * The first pass writes the shared RGBA8 scratch, the second writes back to main.
 * Never bridge another draw, a depth clear or a retained history image.
 */
public final class ScreenPassPair {
    private static boolean enabled;
    private static GpuTexture output, scratch;
    private static int width, height;

    private ScreenPassPair() {}

    public static void begin(boolean active) {
        enabled = active;
    }

    static boolean canProduce(Framebuffer fb) {
        if (!enabled) return false;
        GpuTexture color = fb.getColorAttachment();
        int required = GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST;
        var view = fb.getColorAttachmentView();
        return color.getFormat() == TextureFormat.RGBA8 && (color.usage() & required) == required
                && view != null && view.getWidth(0) == fb.textureWidth && view.getHeight(0) == fb.textureHeight;
    }

    static void produced(Framebuffer fb, GpuTexture intermediate) {
        scratch = intermediate;
        output = fb.getColorAttachment();
        width = fb.textureWidth;
        height = fb.textureHeight;
    }

    static boolean canConsume(Framebuffer fb, GpuTexture intermediate) {
        if (scratch == null) return false;
        if (scratch == intermediate && output == fb.getColorAttachment()
                && width == fb.textureWidth && height == fb.textureHeight) return true;
        end();
        return false;
    }

    static void consumed() {
        scratch = output = null;
    }

    public static void end() {
        enabled = false;
        if (scratch == null) return;
        try {
            // The second effect can skip a frame (e.g. no previous camera for motion blur).
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                    scratch, output, 0, 0, 0, 0, 0, width, height);
        } finally {
            consumed();
        }
    }
}
