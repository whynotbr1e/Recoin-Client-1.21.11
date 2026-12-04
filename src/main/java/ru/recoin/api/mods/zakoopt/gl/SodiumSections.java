package ru.recoin.api.mods.zakoopt.gl;

import lombok.experimental.UtilityClass;
import net.caffeinemc.mods.sodium.client.render.chunk.data.SectionRenderDataUnsafe;

@UtilityClass
public class SodiumSections {
	public long count(long data, int facing) {
		return SectionRenderDataUnsafe.getVertexCount(data, facing);
	}
}
