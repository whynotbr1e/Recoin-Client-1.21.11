package ru.recoin.mixins.zakoopt.hud;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.hud.HudCache;
import ru.recoin.api.mods.zakoopt.hud.HudDelta;

@Mixin(RenderTickCounter.Dynamic.class)
public class DeltaTrackerHudMixin {
	@ModifyReturnValue(method = "getDynamicDeltaTicks", at = @At("RETURN"))
	private float zakoopt$hudDelta(float delta) {
		return HudCache.suppressLiveParts ? HudDelta.sinceRefresh() : delta;
	}
}
