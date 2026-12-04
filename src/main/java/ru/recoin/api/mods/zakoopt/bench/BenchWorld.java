package ru.recoin.api.mods.zakoopt.bench;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.level.LevelInfo;
import net.minecraft.world.rule.GameRules;

@UtilityClass
public class BenchWorld {
	public final boolean LEGACY_SNBT = false;

	public LevelInfo settings(String name) {
		return new LevelInfo(name, GameMode.CREATIVE, false, Difficulty.EASY, true, new GameRules(DataConfiguration.SAFE_MODE.enabledFeatures()),
				DataConfiguration.SAFE_MODE);
	}

	public void leave(MinecraftClient mc) {
		mc.disconnect(ClientWorld.QUITTING_MULTIPLAYER_TEXT);
	}
}
