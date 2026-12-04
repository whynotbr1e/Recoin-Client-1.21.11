package ru.recoin.api.mods.zakoopt.feature.items;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "item_single_copy",
	visual = true,
	group = FeatureGroup.ITEMS,
	enabled = false,
	mixins = "entity.ItemClusterRenderStateMixin"
)
public class ItemSingleCopyFeature extends Feature {
}
