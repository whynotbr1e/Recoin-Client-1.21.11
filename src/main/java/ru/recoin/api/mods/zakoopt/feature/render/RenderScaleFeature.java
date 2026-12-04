package ru.recoin.api.mods.zakoopt.feature.render;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.feature.Features;
import ru.recoin.api.mods.zakoopt.feature.Range;
import ru.recoin.api.mods.zakoopt.feature.Setting;

@FeatureData(
	key = "render_scale",
	group = FeatureGroup.RENDER,
	enabled = false,
	mixins = "gl.GameRendererScaleMixin"
)
public class RenderScaleFeature extends Feature {
	@Setting(key = "render_scale_percent")
	@Range(min = 50, max = 90, unit = "zakoopt.percent")
	public int percent = 75;

	@Override
	public String blocked() {
		return Features.shaders() ? "Iris" : null;
	}
}
