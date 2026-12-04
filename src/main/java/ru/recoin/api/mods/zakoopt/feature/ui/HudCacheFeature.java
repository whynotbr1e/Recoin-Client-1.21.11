package ru.recoin.api.mods.zakoopt.feature.ui;

import ru.recoin.api.mods.zakoopt.MixinPlugin;
import ru.recoin.api.mods.zakoopt.ZakoOptConfig;
import ru.recoin.api.mods.zakoopt.bench.BenchView;
import ru.recoin.api.mods.zakoopt.feature.Feature;
import ru.recoin.api.mods.zakoopt.feature.FeatureData;
import ru.recoin.api.mods.zakoopt.feature.FeatureGroup;
import ru.recoin.api.mods.zakoopt.hud.HudWorth;

import java.util.Objects;

@FeatureData(
	key = "hud_cache",
	group = FeatureGroup.INTERFACE,
	mixins = {"hud.GuiRendererMixin", "hud.GuiRendererTargetMixin", "hud.GuiHudMixin"},
	bench = BenchView.OVERVIEW
)
public class HudCacheFeature extends Feature {
	@Override
	public String blocked() {
		return MixinPlugin.VULKAN ? "VulkanMod" : ZakoOptConfig.FOREIGN_HUD ? ZakoOptConfig.FOREIGN_HUD_MOD
				: HudWorth.isMainSwapped() ? Objects.requireNonNullElse(HudWorth.getSwappedBy(), "zakoopt.blocked.other_mod") : null;
	}
}
