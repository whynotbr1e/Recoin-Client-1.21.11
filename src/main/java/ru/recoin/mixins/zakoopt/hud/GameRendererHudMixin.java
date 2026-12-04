package ru.recoin.mixins.zakoopt.hud;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.toast.ToastManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.hud.HudCache;
import ru.recoin.api.mods.zakoopt.hud.HudGraphics;

@Mixin(GameRenderer.class)
public class GameRendererHudMixin {
	@Shadow
	@Final
	private GuiRenderState guiState;
	@Shadow
	@Final
	private MinecraftClient client;

	@Inject(method = "render", at = @At("HEAD"))
	private void zakoopt$hudFrame(RenderTickCounter deltaTracker, boolean renderLevel, CallbackInfo ci) {
		HudCache.beginFrame(renderLevel);
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"))
	private void zakoopt$hud(InGameHud gui, DrawContext graphics, RenderTickCounter deltaTracker, Operation<Void> original) {
		if (!HudCache.active()) {
			original.call(gui, graphics, deltaTracker);
		} else if (!HudCache.skipExtraction()) {
			HudCache.suppressLiveParts = true;
			try {
				HudCache.extractIntoTexture(() -> original.call(gui, graphics, deltaTracker));
			} finally {
				HudCache.suppressLiveParts = false;
			}
		}
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderAutosaveIndicator(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"))
	private void zakoopt$savingIndicator(InGameHud gui, DrawContext graphics, RenderTickCounter deltaTracker, Operation<Void> original) {
		if (!HudCache.skipExtraction()) {
			original.call(gui, graphics, deltaTracker);
		}
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/toast/ToastManager;draw(Lnet/minecraft/client/gui/DrawContext;)V"))
	private void zakoopt$toasts(ToastManager toasts, DrawContext graphics, Operation<Void> original) {
		if (!HudCache.skipExtraction()) {
			original.call(toasts, graphics);
		}
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderDebugHud(Lnet/minecraft/client/gui/DrawContext;)V"))
	private void zakoopt$debugOverlay(InGameHud gui, DrawContext graphics, Operation<Void> original) {
		if (!HudCache.skipExtraction()) {
			original.call(gui, graphics);
		}
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderDeferredSubtitles()V"))
	private void zakoopt$subtitles(InGameHud gui, Operation<Void> original) {
		if (!HudCache.skipExtraction()) {
			original.call(gui);
		}
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
	private void zakoopt$drawHud(GuiRenderer renderer, GpuBufferSlice fog, Operation<Void> original, RenderTickCounter deltaTracker, boolean renderLevel) {
		if (!HudCache.active()) {
			original.call(renderer, fog);
			return;
		}
		if (!HudCache.skipExtraction()) {
			HudCache.drawIntoTexture(() -> original.call(renderer, fog));
		}
		if (!client.options.hudHidden) {
			DrawContext graphics = HudGraphics.create(client, guiState);
			GuiInvoker gui = (GuiInvoker) client.inGameHud;
			gui.zakoopt$renderCameraOverlays(graphics, deltaTracker);
			gui.zakoopt$renderCrosshair(graphics, deltaTracker);
			original.call(renderer, fog);
		}
		HudCache.composite();
	}
}
