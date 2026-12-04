package ru.recoin.api.mods.zakoopt.entity;

import com.mojang.blaze3d.vertex.VertexFormat;
import lombok.experimental.UtilityClass;
import net.minecraft.client.render.VertexFormats;

@UtilityClass
public class EntityFormat {
	public final VertexFormat FORMAT = VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL;
}
