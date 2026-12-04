package ru.recoin.mixins.zakoopt.hud;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;
import ru.recoin.api.mods.zakoopt.hud.HudCache;

@Mixin(Framebuffer.class)
public class RenderTargetHudMixin {
	@ModifyReturnValue(method = "getColorAttachment", at = @At("RETURN"))
	private GpuTexture zakoopt$hudColor(GpuTexture texture) {
		Framebuffer hud = HudCache.redirect((Framebuffer) (Object) this);
		return hud != null ? hud.getColorAttachment() : texture;
	}

	@ModifyReturnValue(method = "getColorAttachmentView", at = @At("RETURN"))
	private GpuTextureView zakoopt$hudColorView(GpuTextureView view) {
		Framebuffer hud = HudCache.redirect((Framebuffer) (Object) this);
		return hud != null ? hud.getColorAttachmentView() : view;
	}

	@ModifyReturnValue(method = "getDepthAttachment", at = @At("RETURN"))
	private GpuTexture zakoopt$hudDepth(GpuTexture texture) {
		Framebuffer hud = HudCache.redirect((Framebuffer) (Object) this);
		return hud != null ? hud.getDepthAttachment() : texture;
	}

	@ModifyReturnValue(method = "getDepthAttachmentView", at = @At("RETURN"))
	private GpuTextureView zakoopt$hudDepthView(GpuTextureView view) {
		Framebuffer hud = HudCache.redirect((Framebuffer) (Object) this);
		return hud != null ? hud.getDepthAttachmentView() : view;
	}
}
