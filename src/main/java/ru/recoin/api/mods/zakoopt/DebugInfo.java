package ru.recoin.api.mods.zakoopt;

import ru.recoin.api.mods.zakoopt.feature.Features;

import lombok.experimental.UtilityClass;
import ru.recoin.api.mods.zakoopt.gl.RingAutoTune;
import ru.recoin.api.mods.zakoopt.hud.HudWorth;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

@UtilityClass
public class DebugInfo {
	private List<ZakoOptions.Toggle> available;
	public final List<Supplier<List<String>>> EXTRA = new CopyOnWriteArrayList<>();

	public List<String> lines() {
		List<String> lines = new ArrayList<>();
		lines.add(line());
		lines.addAll(Guard.lines());
		EXTRA.forEach(extra -> lines.addAll(extra.get()));
		return lines;
	}

	public String line() {
		if (available == null) {
			available = ZakoOptions.GROUPS.stream().flatMap(g -> g.options().stream())
					.filter(o -> o instanceof ZakoOptions.Toggle && o.available()).map(o -> (ZakoOptions.Toggle) o).toList();
		}
		long on = available.stream().filter(t -> t.get().get()).count();
		String ring = !Features.IMMEDIATE_RING.value ? "off" : Features.IMMEDIATE_RING.forced() ? (Features.IMMEDIATE_RING.on ? "on" : "off") + " (forced)"
				: ZakoOptConfig.RING_PRESENT ? RingAutoTune.status() : "n/a";
		String hud = MixinPlugin.VULKAN ? "off (VulkanMod)" : ZakoOptConfig.FOREIGN_HUD ? "off (" + ZakoOptConfig.FOREIGN_HUD_MOD + ")" : HudWorth.isMainSwapped() ? "off (main target swapped by " + Objects.requireNonNullElse(HudWorth.getSwappedBy(), "another mod") + ")" : !Features.HUD_CACHE.value ? "off" : HudWorth.isWorth() ? "on" : "idle (FPS too close to monitor rate)";
		if (!ZakoOptConfig.enabled) {
			return "ZakoOpt " + ZakoOptions.VERSION + ": off";
		}
		return "ZakoOpt " + ZakoOptions.VERSION + ": " + on + "/" + available.size() + " on, ring " + ring + ", HUD cache " + hud + ", cores " + ru.recoin.api.mods.zakoopt.cpu.CorePin.status();
	}
}
