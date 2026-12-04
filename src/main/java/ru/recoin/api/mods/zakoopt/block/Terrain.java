package ru.recoin.api.mods.zakoopt.block;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;

@UtilityClass
public class Terrain {
	public void rebuild() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc != null && mc.world != null && mc.worldRenderer != null) {
			mc.worldRenderer.reload();
		}
	}
}
