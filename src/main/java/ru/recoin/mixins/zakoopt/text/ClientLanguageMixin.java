package ru.recoin.mixins.zakoopt.text;

import ru.recoin.api.mods.zakoopt.feature.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.resource.language.TranslationStorage;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import ru.recoin.api.mods.zakoopt.text.LruMap;
import ru.recoin.api.mods.zakoopt.text.StableText;

@Mixin(TranslationStorage.class)
public class ClientLanguageMixin {
	@Unique
	private final Map<Text, OrderedText> zakoopt$visualOrder = new LruMap<>(1024);
	@Unique
	private final Map<Text, OrderedText> zakoopt$byIdentity = new IdentityHashMap<>();

	@Inject(method = "reorder", at = @At("HEAD"), cancellable = true)
	private void zakoopt$cached(StringVisitable text, CallbackInfoReturnable<OrderedText> cir) {
		if (!(text instanceof Text component) || !Features.BIDI_CACHE.on) {
			return;
		}
		boolean identity = Features.MICRO_OPTS.stableResults;
		OrderedText cached;
		synchronized (zakoopt$visualOrder) {
			cached = identity ? zakoopt$byIdentity.get(component) : null;
			if (cached == null) {
				cached = zakoopt$visualOrder.get(component);
				if (cached != null && identity) {
					zakoopt$remember(component, cached);
				}
			}
		}
		if (cached != null) {
			cir.setReturnValue(cached);
		}
	}

	@Inject(method = "reorder", at = @At("RETURN"), cancellable = true)
	private void zakoopt$store(StringVisitable text, CallbackInfoReturnable<OrderedText> cir) {
		if (text instanceof Text component && Features.BIDI_CACHE.on) {
			OrderedText stable = StableText.mark(cir.getReturnValue());
			synchronized (zakoopt$visualOrder) {
				zakoopt$visualOrder.put(component, stable);
				if (Features.MICRO_OPTS.stableResults) {
					zakoopt$remember(component, stable);
				}
			}
			cir.setReturnValue(stable);
		}
	}

	@Unique
	private void zakoopt$remember(Text component, OrderedText value) {
		if (zakoopt$byIdentity.size() >= 2048) {
			zakoopt$byIdentity.clear();
		}
		zakoopt$byIdentity.put(component, value);
	}
}
