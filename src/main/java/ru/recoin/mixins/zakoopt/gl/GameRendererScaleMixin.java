package ru.recoin.mixins.zakoopt.gl;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlobalSettings;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.gl.RenderScale;

@Mixin(GameRenderer.class)
public class GameRendererScaleMixin {
	@Shadow
	@Final
	private MinecraftClient client;

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/GlobalSettings;set(IIDJLnet/minecraft/client/render/RenderTickCounter;ILnet/minecraft/client/render/Camera;Z)V"))
	private void zakoopt$scaleGlobals(GlobalSettings uniform, int width, int height, double glintAlpha, long gameTime, RenderTickCounter deltaTracker,
			int menuBlurRadius, Camera camera, boolean useRgss, Operation<Void> original) {
		original.call(uniform, width, height, glintAlpha, gameTime, deltaTracker, menuBlurRadius, camera, useRgss);
		RenderScale.globals((low, w, h) -> original.call(low, w, h, glintAlpha, gameTime, deltaTracker, menuBlurRadius, camera, useRgss));
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V"))
	private void zakoopt$scale(GameRenderer renderer, RenderTickCounter deltaTracker, Operation<Void> original) {
		RenderScale.begin(client);
		try {
			original.call(renderer, deltaTracker);
		} finally {
			RenderScale.end(client);
		}
	}
}
