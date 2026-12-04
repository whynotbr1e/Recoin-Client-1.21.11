package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "fast_blit",
	group = FeatureGroup.RENDER,
	mixins = "gl.RenderTargetBlitMixin",
	bench = BenchView.OVERVIEW
)
public class FastBlitFeature extends Feature {
}
