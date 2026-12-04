package ru.recoin.mixins.zakoopt.text;

import net.minecraft.client.font.FontManager;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.text.PreparedTextCache;

@Mixin(FontManager.class)
public class FontManagerMixin {
	@Inject(method = "reload(Lnet/minecraft/client/font/FontManager$ProviderIndex;Lnet/minecraft/util/profiler/Profiler;)V", at = @At("TAIL"))
	private void zakoopt$clearOnReload(CallbackInfo ci) {
		PreparedTextCache.clear();
	}

	@Inject(method = "setActiveFilters", at = @At("TAIL"))
	private void zakoopt$clearOnOptions(GameOptions options, CallbackInfo ci) {
		PreparedTextCache.clear();
	}
}
