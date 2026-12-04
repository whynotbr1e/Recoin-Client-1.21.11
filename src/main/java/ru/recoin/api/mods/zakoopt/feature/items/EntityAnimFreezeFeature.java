package ru.recoin.api.mods.zakoopt.feature.items;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Range;
import ru.recoin.api.mods.zakoopt.feature.Setting;

@FeatureData(
	key = "entity_anim_freeze",
	visual = true,
	group = FeatureGroup.ITEMS,
	enabled = false,
	mixins = {"entity.ModelFeatureRendererMixin", "entity.LivingEntityAnimFreezeMixin"}
)
public class EntityAnimFreezeFeature extends Feature {
	@Setting(key = "entity_anim_distance")
	@Range(min = 4, max = 96)
	public int distance = 16;
}
