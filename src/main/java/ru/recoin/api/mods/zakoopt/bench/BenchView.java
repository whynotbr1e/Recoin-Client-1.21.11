package ru.recoin.api.mods.zakoopt.bench;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum BenchView {
	NONE(""),
	TERRAIN("terrain"),
	OVERVIEW("overview"),
	CROWD("crowd"),
	ITEMS("items"),
	BLOCKS("blocks"),
	PISTONS("pistons"),
	HOLOGRAMS("holograms");

	private final String key;
}
