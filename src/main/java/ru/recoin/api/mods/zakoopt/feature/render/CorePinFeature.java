package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.cpu.CorePin;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "core_pin",
	group = FeatureGroup.RENDER,
	enabled = false,
	bench = BenchView.CROWD
)
public class CorePinFeature extends Feature {
	@Override
	public String blocked() {
		return CorePin.available() ? null : "zakoopt.blocked.cores_same";
	}

	@Override
	public void refresh() {
		super.refresh();
		CorePin.set(on);
		CorePin.check();
	}
}
