package ru.recoin.mixins.zakoopt.gl;

import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.gl.GpuTimers;

@Mixin(GameRenderer.class)
public class GameRendererTimerMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void zakoopt$beginFrame(CallbackInfo ci) {
		GpuTimers.beginFrame();
	}

	@Inject(method = "renderHand", at = @At("HEAD"))
	private void zakoopt$markHand(CallbackInfo ci) {
		GpuTimers.mark("hand");
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"))
	private void zakoopt$markHud(CallbackInfo ci) {
		GpuTimers.mark("hud");
	}
}
