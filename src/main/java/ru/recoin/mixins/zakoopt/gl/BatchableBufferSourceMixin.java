package ru.recoin.mixins.zakoopt.gl;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.BufferAllocator;
import net.raphimc.immediatelyfast.feature.core.BatchableBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.mods.zakoopt.gl.RingBuilders;

@Mixin(value = BatchableBufferSource.class, remap = false)
public class BatchableBufferSourceMixin {
	@Inject(method = {"getBuffer", "method_73477"}, at = @At("HEAD"))
	private void zakoopt$renderType(RenderLayer type, CallbackInfoReturnable<VertexConsumer> cir) {
		RingBuilders.current = type;
	}

	@WrapOperation(method = "getNextByteBufferBuilder", at = @At(value = "INVOKE", target = "Lnet/raphimc/immediatelyfast/feature/core/ByteBufferBuilderPool;borrowBufferBuilder()Lnet/minecraft/client/util/BufferAllocator;"))
	private BufferAllocator zakoopt$ringBuilder(Operation<BufferAllocator> original) {
		BufferAllocator builder = RingBuilders.create();
		return builder != null ? builder : original.call();
	}
}
