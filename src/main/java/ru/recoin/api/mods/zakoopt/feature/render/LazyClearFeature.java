package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "lazy_clear",
	group = FeatureGroup.RENDER,
	mixins = "gl.GlCommandEncoderClearMixin",
	bench = BenchView.OVERVIEW
)
public class LazyClearFeature extends Feature {
}
