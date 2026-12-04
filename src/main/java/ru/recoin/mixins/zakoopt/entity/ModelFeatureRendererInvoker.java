package ru.recoin.mixins.zakoopt.entity;

import net.minecraft.client.render.OutlineVertexConsumerProvider;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ModelCommandRenderer.class)
public interface ModelFeatureRendererInvoker {
	@Invoker("render")
	<S> void zakoopt$renderModel(OrderedRenderCommandQueueImpl.ModelCommand<S> submit, RenderLayer renderType, VertexConsumer consumer,
								  OutlineVertexConsumerProvider outline, VertexConsumerProvider.Immediate crumbling);
}
