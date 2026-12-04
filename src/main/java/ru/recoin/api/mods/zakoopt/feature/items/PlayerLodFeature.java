package ru.recoin.api.mods.zakoopt.feature.items;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Range;
import ru.recoin.api.mods.zakoopt.feature.Setting;

@FeatureData(
	key = "player_lod",
	visual = true,
	group = FeatureGroup.ITEMS,
	mixins = {"entity.AvatarLodMixin", "entity.PlayerLodMixin"}
)
public class PlayerLodFeature extends Feature {
	@Setting(key = "player_lod_distance")
	@Range(min = 8, max = 96)
	public int distance = 35;
}
