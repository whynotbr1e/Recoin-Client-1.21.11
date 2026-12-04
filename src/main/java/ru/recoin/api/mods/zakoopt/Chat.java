package ru.recoin.api.mods.zakoopt;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

@UtilityClass
public class Chat {
	public boolean ready() {
		return MinecraftClient.getInstance().player != null;
	}

	public void show(Text text) {
		MinecraftClient.getInstance().inGameHud.getChatHud().addMessage(text);
	}
}
