package ru.recoin.api.mods.zakoopt.hud;

import lombok.Getter;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import ru.recoin.api.mods.zakoopt.Mods;

import java.util.Objects;

@UtilityClass
@Slf4j(topic = "zakoopt")
public class HudWorth {
	private final double OFF_BELOW = 1.5;
	private final double ON_ABOVE = 2.0;
	private double frameNs;
	private long last;
	@Getter
	private boolean worth = true;
	@Getter
	private boolean mainSwapped;
	@Getter
	private String swappedBy;

	public boolean update(long now, long refreshNs) {
		long dt = now - last;
		last = now;
		if (dt > 0 && dt < 1_000_000_000L) {
			frameNs = frameNs == 0 ? dt : frameNs * 0.95 + dt * 0.05;
		}
		double framesPerRefresh = frameNs == 0 ? ON_ABOVE : refreshNs / frameNs;
		if (worth ? framesPerRefresh < OFF_BELOW : framesPerRefresh > ON_ABOVE) {
			worth = !worth;
		}
		return worth;
	}

	public void mainSwapped(Object target) {
		if (!mainSwapped) {
			mainSwapped = true;
			swappedBy = Mods.owner(target.getClass());
			if (swappedBy != null) {
				log.warn("HUD cache turned off: {} swaps the main render target while the HUD draws", swappedBy);
			} else {
				String suspect = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
						.walk(frames -> frames.map(Mods::owner).filter(Objects::nonNull).findFirst().orElse(null));
				log.warn("HUD cache turned off: another mod swaps the main render target while the HUD draws{}", suspect == null ? "" : " (possibly " + suspect + ")");
			}
		}
	}
}
