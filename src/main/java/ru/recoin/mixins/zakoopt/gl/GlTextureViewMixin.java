package ru.recoin.mixins.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.gl.BufferManager;
import net.minecraft.client.texture.GlTextureView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GlTextureView.class)
public class GlTextureViewMixin {
	@Inject(method = "getOrCreateFramebuffer", at = @At("HEAD"), cancellable = true)
	private void zakoopt$shareTextureFbo(BufferManager dsa, GpuTexture depth, CallbackInfoReturnable<Integer> cir) {
		GlTextureView view = (GlTextureView) (Object) this;
		if (view.baseMipLevel() == 0 && Features.FBO_SHARE.on) {
			cir.setReturnValue(view.texture().getOrCreateFramebuffer(dsa, depth));
		}
	}
}
