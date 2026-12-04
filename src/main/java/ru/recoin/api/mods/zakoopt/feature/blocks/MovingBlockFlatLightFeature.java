package ru.recoin.api.mods.zakoopt.feature.blocks;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "moving_block_flat_light",
	visual = true,
	group = FeatureGroup.BLOCKS,
	mixins = "block.NonTerrainBlockRenderContextMixin"
)
public class MovingBlockFlatLightFeature extends Feature {
}
