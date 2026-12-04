package ru.recoin.api.mods.zakoopt.feature.spawners;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Range;
import ru.recoin.api.mods.zakoopt.feature.Setting;

@FeatureData(
	key = "spawner_cull",
	visual = true,
	group = FeatureGroup.SPAWNERS,
	mixins = "block.SpawnerRendererMixin"
)
public class SpawnerCullFeature extends Feature {
	@Setting(key = "spawner_distance")
	@Range(min = 4, max = 64)
	public int distance = 16;
}
