package ru.recoin.api.mods.zakoopt.feature;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import net.minecraft.text.Text;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum FeatureGroup {
	RENDER("render"),
	ITEMS("items"),
	SPAWNERS("spawners"),
	BLOCKS("blocks"),
	PARTICLES("particles"),
	INTERFACE("interface"),
	MEMORY("memory");

	private final String key;

	public Text title() {
		return Text.translatable("zakoopt.group." + key);
	}

	public Text description() {
		return Text.translatable("zakoopt.group." + key + ".description");
	}
}
