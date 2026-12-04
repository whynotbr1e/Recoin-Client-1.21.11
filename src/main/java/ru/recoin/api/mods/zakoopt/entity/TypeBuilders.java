package ru.recoin.api.mods.zakoopt.entity;

import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexFormat;
import lombok.experimental.UtilityClass;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.BufferAllocator;

@UtilityClass
public class TypeBuilders {
	public BufferBuilder create(BufferAllocator buffer, RenderLayer type) {
		return new BufferBuilder(buffer, type.getDrawMode(), type.getVertexFormat());
	}

	public int positionOffset(VertexFormat format) {
		return format.getOffset(VertexFormatElement.POSITION);
	}
}
