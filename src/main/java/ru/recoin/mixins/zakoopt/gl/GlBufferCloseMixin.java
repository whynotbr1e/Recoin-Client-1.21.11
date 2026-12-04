package ru.recoin.mixins.zakoopt.gl;

import net.minecraft.client.gl.GlGpuBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.gl.TexBufferCache;

@Mixin(GlGpuBuffer.class)
public class GlBufferCloseMixin {
	@Inject(method = "close", at = @At("HEAD"))
	private void zakoopt$forget(CallbackInfo ci) {
		TexBufferCache.forget();
	}
}
