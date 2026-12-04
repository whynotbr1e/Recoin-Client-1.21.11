package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Features;

@FeatureData(
	key = "occlusion_cull",
	group = FeatureGroup.RENDER,
	enabled = false,
	mixins = "gl.SodiumOcclusionCullMixin"
)
public class OcclusionCullFeature extends Feature {
	@Override
	public String blocked() {
		return Features.shaders() ? "Iris" : null;
	}
}
