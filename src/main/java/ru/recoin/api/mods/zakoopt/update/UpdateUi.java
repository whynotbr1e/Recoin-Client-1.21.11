package ru.recoin.api.mods.zakoopt.update;

import java.net.URI;
import lombok.experimental.UtilityClass;
import net.minecraft.util.Util;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

@UtilityClass
public class UpdateUi {
	public void open(URI url) {
		Util.getOperatingSystem().open(url);
	}

	public void setScreen(Screen screen) {
		MinecraftClient.getInstance().setScreen(screen);
	}
}
