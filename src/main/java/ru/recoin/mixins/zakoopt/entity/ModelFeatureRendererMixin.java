package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.OutlineVertexConsumerProvider;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.entity.AnimFreeze;
import ru.recoin.api.mods.zakoopt.entity.ParallelModelHook;
import ru.recoin.api.mods.zakoopt.entity.StateEntity;

@Mixin(ModelCommandRenderer.class)
public class ModelFeatureRendererMixin {
	@Inject(method = "render(Lnet/minecraft/client/render/command/BatchingRenderCommandQueue;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/render/OutlineVertexConsumerProvider;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;)V", at = @At("HEAD"), cancellable = true)
	private void zakoopt$parallel(BatchingRenderCommandQueue collection, VertexConsumerProvider.Immediate buffers, OutlineVertexConsumerProvider outline,
								  VertexConsumerProvider.Immediate crumbling, CallbackInfo ci) {
		if (ParallelModelHook.render((ModelCommandRenderer) (Object) this, collection.getModelCommands(), buffers, outline, crumbling)) {
			ci.cancel();
		}
	}

	@WrapOperation(method = "render(Lnet/minecraft/client/render/command/OrderedRenderCommandQueueImpl$ModelCommand;Lnet/minecraft/client/render/RenderLayer;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/client/render/OutlineVertexConsumerProvider;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V", ordinal = 0))
	private void zakoopt$frozenAnimation(Model<?> model, MatrixStack poseStack, VertexConsumer consumer, int light, int overlay, int color, Operation<Void> original,
										 OrderedRenderCommandQueueImpl.ModelCommand<?> submit, RenderLayer renderType, VertexConsumer rawConsumer,
										 OutlineVertexConsumerProvider outline, VertexConsumerProvider.Immediate buffers) {
		if (Features.ENTITY_ANIM_FREEZE.on && submit.state() instanceof EntityRenderState state) {
			Entity entity = ((StateEntity) state).zakoopt$entity();
			if (entity != null && AnimFreeze.render(entity, model, renderType, submit.sprite(), poseStack.peek().getPositionMatrix(), rawConsumer,
					target -> original.call(model, poseStack, target, light, overlay, color))) {
				return;
			}
		}
		original.call(model, poseStack, consumer, light, overlay, color);
	}
}
