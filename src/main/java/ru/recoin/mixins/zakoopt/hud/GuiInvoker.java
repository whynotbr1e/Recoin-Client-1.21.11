package ru.recoin.mixins.zakoopt.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(InGameHud.class)
public interface GuiInvoker {
	@Invoker("renderMiscOverlays")
	void zakoopt$renderCameraOverlays(DrawContext graphics, RenderTickCounter deltaTracker);

	@Invoker("renderCrosshair")
	void zakoopt$renderCrosshair(DrawContext graphics, RenderTickCounter deltaTracker);
}
