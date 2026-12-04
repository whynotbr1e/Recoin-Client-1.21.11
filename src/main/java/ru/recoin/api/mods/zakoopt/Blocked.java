package ru.recoin.api.mods.zakoopt;

import lombok.experimental.UtilityClass;
import net.minecraft.text.Text;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.Features;

@UtilityClass
public class Blocked {
	public Text reason(String key) {
		Feature feature = Features.byKey(key);
		String cause = feature == null ? null : feature.blocked();
		return cause == null ? null : Text.translatable("zakoopt.blocked",
				cause.startsWith("zakoopt.") ? Text.translatable(cause) : Text.literal(cause));
	}
}
