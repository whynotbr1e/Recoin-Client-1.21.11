package ru.recoin.api.mods.zakoopt.gl;

import com.mojang.blaze3d.vertex.VertexFormat;
import lombok.experimental.UtilityClass;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import net.minecraft.client.render.VertexConsumer;
import org.lwjgl.system.MemoryStack;

@UtilityClass
class SodiumVertices {
	private Object lastWriter;

	boolean accepts(VertexConsumer consumer) {
		if (consumer == lastWriter) {
			return true;
		}
		if (VertexBufferWriter.tryOf(consumer) == null) {
			return false;
		}
		lastWriter = consumer;
		return true;
	}

	void push(VertexConsumer consumer, MemoryStack stack, long src, int count, VertexFormat format) {
		(consumer == lastWriter ? (VertexBufferWriter) consumer : VertexBufferWriter.of(consumer)).push(stack, src, count, format);
	}
}
