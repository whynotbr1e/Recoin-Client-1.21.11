package ru.recoin.api.mods.zakoopt.gl;

import com.mojang.blaze3d.vertex.VertexFormat;
import lombok.experimental.UtilityClass;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.render.VertexConsumer;
import org.lwjgl.system.MemoryStack;

@UtilityClass
public class RawVertices {
	private final boolean SODIUM = FabricLoader.getInstance().isModLoaded("sodium");

	public boolean accepts(VertexConsumer consumer, VertexFormat format) {
		if (consumer instanceof RawBuffer raw && !raw.zakoopt$accepts(format)) {
			return false;
		}
		return SODIUM ? SodiumVertices.accepts(consumer) : consumer instanceof RawBuffer;
	}

	public void push(VertexConsumer consumer, MemoryStack stack, long src, int count, VertexFormat format) {
		if (SODIUM) {
			SodiumVertices.push(consumer, stack, src, count, format);
		} else {
			((RawBuffer) consumer).zakoopt$push(src, count);
		}
	}
}
