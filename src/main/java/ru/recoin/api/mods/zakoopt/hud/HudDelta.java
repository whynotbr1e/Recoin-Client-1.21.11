package ru.recoin.api.mods.zakoopt.hud;

import lombok.experimental.UtilityClass;

@UtilityClass
public class HudDelta {
	private float sinceRefresh;
	private boolean spent = true;

	public void idle() {
		spent = true;
	}

	public void frame(boolean refresh, float delta) {
		sinceRefresh = (spent ? 0 : sinceRefresh) + delta;
		spent = refresh;
	}

	public float sinceRefresh() {
		return sinceRefresh;
	}
}
