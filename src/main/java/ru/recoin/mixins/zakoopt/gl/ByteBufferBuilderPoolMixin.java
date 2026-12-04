package ru.recoin.mixins.zakoopt.gl;

import net.minecraft.client.util.BufferAllocator;
import net.raphimc.immediatelyfast.feature.core.ByteBufferBuilderPool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.gl.RingBuilders;

@Mixin(value = ByteBufferBuilderPool.class, remap = false)
public class ByteBufferBuilderPoolMixin {
	@Inject(method = "returnBufferBuilderSafe", at = @At("HEAD"), cancellable = true)
	private static void zakoopt$release(BufferAllocator builder, CallbackInfo ci) {
		if (RingBuilders.release(builder)) {
			ci.cancel();
		}
	}
}
