package ru.recoin.mixins.zakoopt.gl;

import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.gl.GpuTimers;

@Mixin(WorldRenderer.class)
public class LevelTimerMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void zakoopt$markSetup(CallbackInfo ci) {
		GpuTimers.mark("terrain setup, chunk uploads");
	}
}
