package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "outline_skip",
	group = FeatureGroup.RENDER,
	mixins = "entity.LevelRendererOutlineMixin",
	bench = BenchView.CROWD
)
public class OutlineSkipFeature extends Feature {
}
