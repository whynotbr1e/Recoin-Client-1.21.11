package ru.recoin.api.mods.zakoopt.feature.ui;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "prepared_text_cache",
	group = FeatureGroup.INTERFACE,
	mixins = "text.FontMixin",
	bench = BenchView.HOLOGRAMS
)
public class PreparedTextCacheFeature extends Feature {
}
