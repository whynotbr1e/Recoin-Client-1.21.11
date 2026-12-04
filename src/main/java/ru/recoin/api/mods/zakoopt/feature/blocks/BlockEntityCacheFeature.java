package ru.recoin.api.mods.zakoopt.feature.blocks;

import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "block_entity_cache",
	group = FeatureGroup.BLOCKS,
	mixins = "block.ChestRendererMixin",
	bench = BenchView.BLOCKS
)
public class BlockEntityCacheFeature extends Feature {
}
