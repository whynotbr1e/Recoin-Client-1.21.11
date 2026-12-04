package ru.recoin.api.mods.zakoopt.feature.items;

import ru.recoin.api.mods.zakoopt.ZakoOptConfig;
import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Features;

@FeatureData(
	key = "parallel_models",
	group = FeatureGroup.ITEMS,
	mixins = {"entity.ModelParallelMixin", "entity.ModelFeatureRendererMixin"},
	bench = BenchView.CROWD
)
public class ParallelModelsFeature extends Feature {
	@Override
	public String blocked() {
		return ZakoOptConfig.CORES < 4 ? "zakoopt.blocked.cpu" : Features.shaders() ? "Iris" : null;
	}
}
