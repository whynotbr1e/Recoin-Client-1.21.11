package ru.recoin.mixins.zakoopt.gl;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.FrameGraphBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.gl.GpuTimers;

@Mixin(FrameGraphBuilder.class)
public class FrameGraphTimerMixin {
	@WrapOperation(method = "run(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/FrameGraphBuilder$Profiler;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/FrameGraphBuilder$Profiler;push(Ljava/lang/String;)V"))
	private void zakoopt$markPass(FrameGraphBuilder.Profiler inspector, String name, Operation<Void> original) {
		GpuTimers.mark(name);
		original.call(inspector, name);
	}
}
