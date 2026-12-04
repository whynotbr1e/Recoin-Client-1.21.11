package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "writer_cache",
	group = FeatureGroup.RENDER,
	mixins = "gl.VertexConsumerUtilsMixin",
	bench = BenchView.CROWD
)
public class WriterCacheFeature extends Feature {
}
