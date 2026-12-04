package ru.recoin.api.mods.zakoopt.feature.blocks;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.Features;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Range;
import ru.recoin.api.mods.zakoopt.feature.Setting;

@FeatureData(
	key = "far_leaves",
	visual = true,
	group = FeatureGroup.BLOCKS,
	enabled = false,
	mixins = "block.SodiumFarLeavesMixin"
)
public class FarLeavesFeature extends Feature {
	@Setting(key = "far_leaves_distance")
	@Range(min = 16, max = 128)
	public int distance = 32;

	@Override
	public void refresh() {
		boolean was = on;
		super.refresh();
		if (was != on) {
			Features.terrainChanged = true;
		}
	}
}
