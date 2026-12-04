package ru.recoin.api.mods.zakoopt.feature.items;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "resting_items",
	group = FeatureGroup.ITEMS,
	mixins = "entity.ItemEntityRestMixin",
	bench = BenchView.ITEMS
)
public class RestingItemsFeature extends Feature {
}
