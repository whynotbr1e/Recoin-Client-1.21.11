package ru.recoin.mixins.zakoopt.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.block.BlockEntityDistance;

@Mixin(BlockEntityRenderManager.class)
public class BlockEntityRenderDispatcherCullWrapMixin {
	@Shadow
	private Vec3d cameraPos;

	@WrapOperation(method = "getRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/render/block/entity/BlockEntityRenderManager;get(Lnet/minecraft/block/entity/BlockEntity;)Lnet/minecraft/client/render/block/entity/BlockEntityRenderer;"))
	private BlockEntityRenderer<?, ?> zakoopt$earlyCullRenderer(BlockEntityRenderManager self, BlockEntity blockEntity, Operation<BlockEntityRenderer<?, ?>> original) {
		BlockEntityRenderer<?, ?> renderer = original.call(self, blockEntity);
		return BlockEntityDistance.culled(renderer, blockEntity, cameraPos) ? null : renderer;
	}
}
