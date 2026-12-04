package ru.recoin.mixins.zakoopt.hud;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.hud.HudCache;
import ru.recoin.api.mods.zakoopt.hud.MonitorRate;

@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
	@Unique
	private long zakoopt$lastAnimatedRefresh;
	@Unique
	private boolean zakoopt$refreshAnimated;

	@Inject(method = "prepareItemElements", at = @At("HEAD"))
	private void zakoopt$decideRefresh(CallbackInfo ci) {
		long now = System.nanoTime();
		zakoopt$refreshAnimated = !Features.GUI_ANIMATED_ITEMS.on || HudCache.active() || now - zakoopt$lastAnimatedRefresh >= MonitorRate.intervalNs(now);
		if (zakoopt$refreshAnimated) {
			zakoopt$lastAnimatedRefresh = now;
		}
	}

	@ModifyExpressionValue(method = "method_71055", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/KeyedItemRenderState;isAnimated()Z", ordinal = 0))
	private boolean zakoopt$throttleAnimated(boolean animated) {
		return animated && zakoopt$refreshAnimated;
	}

	@WrapOperation(method = "renderPreparedDraws", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;getFramebuffer()Lnet/minecraft/client/gl/Framebuffer;"))
	private Framebuffer zakoopt$hudTarget(MinecraftClient minecraft, Operation<Framebuffer> original) {
		Framebuffer requested = original.call(minecraft);
		Framebuffer target = HudCache.drawTarget(requested);
		return target != null ? target : requested;
	}
}
