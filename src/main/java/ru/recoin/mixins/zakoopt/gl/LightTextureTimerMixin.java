package ru.recoin.mixins.zakoopt.gl;

import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.gl.GpuTimers;

@Mixin(LightmapTextureManager.class)
public class LightTextureTimerMixin {
	@Inject(method = "update", at = @At("HEAD"))
	private void zakoopt$markLightmap(CallbackInfo ci) {
		GpuTimers.mark("lightmap");
	}
}
