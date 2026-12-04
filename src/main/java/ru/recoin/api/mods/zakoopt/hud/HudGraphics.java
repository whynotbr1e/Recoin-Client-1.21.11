package ru.recoin.api.mods.zakoopt.hud;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.state.GuiRenderState;

@UtilityClass
public class HudGraphics {
	public DrawContext create(MinecraftClient minecraft, GuiRenderState state) {
		return new DrawContext(minecraft, state, 0, 0);
	}
}
