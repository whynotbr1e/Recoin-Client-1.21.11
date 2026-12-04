package ru.recoin.mixins.zakoopt.hud;

import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.hud.HudCache;

@Mixin(InGameHud.class)
public class GuiHudMixin {
	@Inject(method = {"renderMiscOverlays", "renderCrosshair"}, at = @At("HEAD"), cancellable = true)
	private void zakoopt$live(CallbackInfo ci) {
		if (HudCache.suppressLiveParts) {
			ci.cancel();
		}
	}
}
