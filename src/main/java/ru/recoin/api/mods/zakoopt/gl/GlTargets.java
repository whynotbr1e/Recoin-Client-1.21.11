package ru.recoin.api.mods.zakoopt.gl;

import lombok.experimental.UtilityClass;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.texture.GlTexture;

@UtilityClass
public class GlTargets {
	public final boolean SAMPLERS = true;

	public int depth(Framebuffer target) {
		return target.getDepthAttachment() instanceof GlTexture t ? t.getGlId() : -1;
	}
}
