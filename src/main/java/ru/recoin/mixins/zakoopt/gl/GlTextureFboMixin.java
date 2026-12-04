package ru.recoin.mixins.zakoopt.gl;

import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.gl.BufferManager;
import net.minecraft.client.texture.GlTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.mods.zakoopt.gl.DepthFbos;

@Mixin(GlTexture.class)
public class GlTextureFboMixin {
	@Inject(method = "getOrCreateFramebuffer", at = @At("RETURN"))
	private void zakoopt$rememberDepth(BufferManager dsa, GpuTexture depth, CallbackInfoReturnable<Integer> cir) {
		if (depth instanceof GlTexture glDepth) {
			DepthFbos.remember((GlTexture) (Object) this, glDepth.getGlId(), cir.getReturnValue());
		}
	}
}
