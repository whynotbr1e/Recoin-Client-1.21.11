package ru.recoin.common.util.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.texture.TextureSetup;

import java.util.IdentityHashMap;
import java.util.Map;

public final class GuiTextureCache {
    private static final Map<GpuTextureView, TextureSetup> TEXTURES = new IdentityHashMap<>();

    private GuiTextureCache() {
    }

    public static void beginFrame() {
        TEXTURES.clear();
    }

    public static TextureSetup get(GpuTextureView texture, GpuSampler sampler) {
        TextureSetup setup = TEXTURES.get(texture);
        if (setup == null || setup.sampler0() != sampler) {
            setup = TextureSetup.of(texture, sampler);
            TEXTURES.put(texture, setup);
        }
        return setup;
    }
}
