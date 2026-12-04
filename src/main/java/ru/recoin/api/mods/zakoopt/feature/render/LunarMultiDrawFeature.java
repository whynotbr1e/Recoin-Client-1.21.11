package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "lunar_multidraw",
	group = FeatureGroup.RENDER,
	config = "lunarMultiDraw",
	mixins = {"gl.LunarMultiDrawMixin", "gl.LunarSodiumMultiDrawMixin"},
	bench = BenchView.TERRAIN
)
public class LunarMultiDrawFeature extends Feature {
}
