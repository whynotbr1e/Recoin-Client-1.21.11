package ru.recoin.mixins.zakoopt.gl;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlTimer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.gl.GpuTimers;

@Mixin(MinecraftClient.class)
public class MinecraftTimerMixin {
	@Shadow
	private double gpuUtilizationPercentage;

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/GlTimer;beginProfile()V"))
	private void zakoopt$ownTimers(GlTimer query, Operation<Void> original) {
		if (!GpuTimers.supported()) {
			original.call(query);
		}
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/GlTimer;endProfile()Lnet/minecraft/client/gl/GlTimer$Query;"))
	private GlTimer.Query zakoopt$ownTimersEnd(GlTimer query, Operation<GlTimer.Query> original) {
		return GpuTimers.supported() ? null : original.call(query);
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void zakoopt$utilization(CallbackInfo ci) {
		if (GpuTimers.supported()) {
			gpuUtilizationPercentage = GpuTimers.utilization();
		}
	}
}
