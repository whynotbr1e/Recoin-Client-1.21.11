package ru.recoin.api.mods.zakoopt.gl;

import com.mojang.blaze3d.buffers.GpuFence;
import lombok.experimental.UtilityClass;
import net.minecraft.client.gl.GlGpuFence;

@UtilityClass
public class RealFence {
	public boolean creating;

	public GpuFence create() {
		return new GlGpuFence();
	}
}
