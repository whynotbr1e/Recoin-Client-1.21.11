package ru.recoin.mixins.zakoopt.hud;

import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.hud.HudCache;

@Mixin(GuiRenderer.class)
public class GuiRendererPipMixin {
	@Inject(method = "prepareSpecialElements", at = @At("HEAD"))
	private void zakoopt$realTarget(CallbackInfo ci) {
		HudCache.pipPrepare = true;
	}

	@Inject(method = "prepareSpecialElements", at = @At("RETURN"))
	private void zakoopt$hudTarget(CallbackInfo ci) {
		HudCache.pipPrepare = false;
	}
}
