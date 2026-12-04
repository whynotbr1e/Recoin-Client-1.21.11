package ru.recoin.mixins.zakoopt.block;

import net.minecraft.client.render.OutlineVertexConsumerProvider;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.render.command.FallingBlockCommandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.block.MovingBlockCache;

@Mixin(FallingBlockCommandRenderer.class)
public class BlockFeatureRendererMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void zakoopt$cachedMovingBlocks(BatchingRenderCommandQueue collection, VertexConsumerProvider.Immediate buffers, BlockRenderManager dispatcher,
											OutlineVertexConsumerProvider outlines, CallbackInfo ci) {
		MovingBlockCache.render(collection.getMovingBlockCommands(), buffers, dispatcher);
	}
}
