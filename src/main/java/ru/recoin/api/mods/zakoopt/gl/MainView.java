package ru.recoin.api.mods.zakoopt.gl;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.math.Vec3d;

@UtilityClass
public class MainView {
	public Framebuffer target() {
		return MinecraftClient.getInstance().getFramebuffer();
	}

	public Vec3d camera() {
		return MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
	}
}
