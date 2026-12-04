package ru.recoin.mixins.zakoopt.gl;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Framebuffer.class)
public interface RenderTargetAccessor {
	@Accessor("colorAttachment")
	GpuTexture zakoopt$colorTexture();

	@Accessor("colorAttachment")
	void zakoopt$colorTexture(GpuTexture texture);

	@Accessor("colorAttachmentView")
	GpuTextureView zakoopt$colorTextureView();

	@Accessor("colorAttachmentView")
	void zakoopt$colorTextureView(GpuTextureView view);

	@Accessor("depthAttachment")
	GpuTexture zakoopt$depthTexture();

	@Accessor("depthAttachment")
	void zakoopt$depthTexture(GpuTexture texture);

	@Accessor("depthAttachmentView")
	GpuTextureView zakoopt$depthTextureView();

	@Accessor("depthAttachmentView")
	void zakoopt$depthTextureView(GpuTextureView view);
}
