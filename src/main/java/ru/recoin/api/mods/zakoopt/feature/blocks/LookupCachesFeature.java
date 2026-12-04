package ru.recoin.api.mods.zakoopt.feature.blocks;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "lookup_caches",
	group = FeatureGroup.BLOCKS,
	mixins = {"gl.RenderTypesMixin", "block.PistonHeadRendererMixin"},
	bench = BenchView.OVERVIEW
)
public class LookupCachesFeature extends Feature {
}
