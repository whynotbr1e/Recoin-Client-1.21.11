package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Features;

@FeatureData(
	key = "ring_zero_copy",
	group = FeatureGroup.RENDER,
	mixins = {"gl.BatchableBufferSourceMixin", "gl.BufferUploaderMixin"},
	bench = BenchView.OVERVIEW
)
public class RingZeroCopyFeature extends Feature {
	@Override
	public String blocked() {
		return Features.shaders() ? "Iris" : null;
	}
}
