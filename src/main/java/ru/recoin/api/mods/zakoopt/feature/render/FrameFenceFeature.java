package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "frame_fence",
	group = FeatureGroup.RENDER,
	mixins = "gl.GlCommandEncoderMixin",
	bench = BenchView.OVERVIEW
)
public class FrameFenceFeature extends Feature {
}
