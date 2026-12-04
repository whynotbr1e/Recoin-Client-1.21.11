package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.ZakoOptConfig;
import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Features;
import ru.recoin.api.mods.zakoopt.feature.Setting;
import ru.recoin.api.mods.zakoopt.gl.RingAutoTune;

@FeatureData(
	key = "immediate_ring",
	group = FeatureGroup.RENDER,
	mixins = {"gl.BatchableBufferSourceMixin", "gl.BufferUploaderMixin"},
	bench = BenchView.OVERVIEW
)
public class ImmediateRingFeature extends Feature {
	@Setting(key = "immediate_ring_force")
	public boolean force = false;

	public boolean forced() {
		return System.getProperty(property()) != null || force;
	}

	@Override
	public void refresh() {
		boolean forced = forced();
		if (Features.active && value && !forced && ZakoOptConfig.RING_PRESENT) {
			RingAutoTune.frame();
		}
		on = flag(value) && (forced || RingAutoTune.ringAllowed());
	}
}
