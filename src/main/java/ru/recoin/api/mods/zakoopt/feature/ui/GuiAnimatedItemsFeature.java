package ru.recoin.api.mods.zakoopt.feature.ui;

import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;

@FeatureData(
	key = "gui_animated_items",
	group = FeatureGroup.INTERFACE,
	mixins = {"hud.GuiRendererMixin", "hud.GuiItemAtlasMixin"}
)
public class GuiAnimatedItemsFeature extends Feature {
}
