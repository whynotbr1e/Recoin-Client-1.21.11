package ru.recoin.api.mods.zakoopt.entity;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.texture.AbstractTexture;

public class AtlasTexture extends AbstractTexture {
	public AtlasTexture(String label, int size) {
		GpuDevice device = RenderSystem.getDevice();
		glTexture = device.createTexture(() -> label, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, TextureFormat.RGBA8, size, size, 1, 1);
		try {
			glTextureView = device.createTextureView(glTexture);
			sampler = RenderSystem.getSamplerCache().getRepeated(FilterMode.NEAREST);
			device.createCommandEncoder().clearColorTexture(glTexture, 0);
		} catch (RuntimeException | Error failure) {
			close();
			throw failure;
		}
	}
}
