package ru.recoin.api.mods.zakoopt;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;

@UtilityClass
public class DebugToggle {
	public void toggle() {
		MinecraftClient.getInstance().debugHudEntryList.toggleF3Enabled();
	}

	public boolean visible() {
		return MinecraftClient.getInstance().debugHudEntryList.isF3Enabled();
	}
}
