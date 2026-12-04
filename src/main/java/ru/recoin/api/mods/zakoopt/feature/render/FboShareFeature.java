package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "fbo_share",
	group = FeatureGroup.RENDER,
	mixins = {"gl.GlCommandEncoderDepthClearMixin", "gl.GlTextureViewMixin"},
	bench = BenchView.OVERVIEW
)
public class FboShareFeature extends Feature {
}
