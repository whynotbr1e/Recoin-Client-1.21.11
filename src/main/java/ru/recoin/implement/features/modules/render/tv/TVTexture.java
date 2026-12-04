package ru.recoin.implement.features.modules.render.tv;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.texture.AbstractTexture;

public class TVTexture extends AbstractTexture {
    public TVTexture() {
        sampler = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
    }

    public boolean update(GpuTexture texture, GpuTextureView view) {
        glTexture = texture;
        glTextureView = view;
        return texture != null && view != null && !texture.isClosed() && !view.isClosed();
    }

    @Override
    public void close() {
        glTexture = null;
        glTextureView = null;
    }
}
