package ru.recoin.mixins.zakoopt.gl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.gl.LunarMultiDraw;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gl.device.GLRenderDevice$ImmediateDrawCommandList")
public class LunarSodiumMultiDrawMixin {
	@Inject(method = "<init>", at = @At("RETURN"), require = 0)
	private void zakoopt$keepMultiDraw(CallbackInfo ci) {
		LunarMultiDraw.keep(this);
	}
}
