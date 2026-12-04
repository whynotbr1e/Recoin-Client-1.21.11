package ru.recoin.mixins.zakoopt.text;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.OrderedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.mods.zakoopt.text.PreparedTextCache;

@Mixin(TextRenderer.class)
public class FontMixin {
	@Inject(method = "prepare(Lnet/minecraft/text/OrderedText;FFIZZI)Lnet/minecraft/client/font/TextRenderer$GlyphDrawable;", at = @At("HEAD"), cancellable = true)
	private void zakoopt$cached(OrderedText text, float x, float y, int color, boolean shadow, boolean includeEmpty, int background,
								CallbackInfoReturnable<TextRenderer.GlyphDrawable> cir) {
		if (PreparedTextCache.enabled() && PreparedTextCache.isStable(text)) {
			TextRenderer.GlyphDrawable cached = PreparedTextCache.get(PreparedTextCache.key(text, x, y, color, shadow, includeEmpty, background));
			if (cached != null) {
				cir.setReturnValue(cached);
			}
		}
	}

	@Inject(method = "prepare(Lnet/minecraft/text/OrderedText;FFIZZI)Lnet/minecraft/client/font/TextRenderer$GlyphDrawable;", at = @At("RETURN"))
	private void zakoopt$store(OrderedText text, float x, float y, int color, boolean shadow, boolean includeEmpty, int background,
							   CallbackInfoReturnable<TextRenderer.GlyphDrawable> cir) {
		if (PreparedTextCache.enabled() && PreparedTextCache.isStable(text)) {
			PreparedTextCache.Key key = PreparedTextCache.key(text, x, y, color, shadow, includeEmpty, background);
			if (!PreparedTextCache.known(key)) {
				PreparedTextCache.put(key, cir.getReturnValue());
			}
		}
	}
}
