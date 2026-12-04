package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(OrderedRenderCommandQueueImpl.class)
public class SubmitNodeStorageMixin {
	@Unique
	private int zakoopt$lastOrder;
	@Unique
	private BatchingRenderCommandQueue zakoopt$last;

	@Inject(method = "getBatchingQueue", at = @At("HEAD"), cancellable = true)
	private void zakoopt$cachedOrder(int order, CallbackInfoReturnable<BatchingRenderCommandQueue> cir) {
		if (zakoopt$last != null && zakoopt$lastOrder == order && Features.MICRO_OPTS.stableResults) {
			cir.setReturnValue(zakoopt$last);
		}
	}

	@Inject(method = "getBatchingQueue", at = @At("RETURN"))
	private void zakoopt$remember(int order, CallbackInfoReturnable<BatchingRenderCommandQueue> cir) {
		zakoopt$lastOrder = order;
		zakoopt$last = cir.getReturnValue();
	}

	@Inject(method = "onNextFrame", at = @At("HEAD"))
	private void zakoopt$forget(CallbackInfo ci) {
		zakoopt$last = null;
	}
}
