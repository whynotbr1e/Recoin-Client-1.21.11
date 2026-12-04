package ru.recoin.mixins.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import net.minecraft.client.render.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.vertex.VertexConsumerUtils", remap = false)
public class VertexConsumerUtilsMixin {
	@Unique
	private static volatile Object zakoopt$lastWriter;

	@WrapMethod(method = "convertOrLog")
	private static VertexBufferWriter zakoopt$cachedConvert(VertexConsumer consumer, Operation<VertexBufferWriter> original) {
		if (consumer == zakoopt$lastWriter && Features.WRITER_CACHE.on) {
			return (VertexBufferWriter) consumer;
		}
		VertexBufferWriter writer = original.call(consumer);
		if (writer == consumer) {
			zakoopt$lastWriter = consumer;
		}
		return writer;
	}
}
