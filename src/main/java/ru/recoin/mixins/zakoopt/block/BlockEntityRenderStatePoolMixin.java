package ru.recoin.mixins.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.ChestBlockEntityRenderer;
import net.minecraft.client.render.block.entity.MobSpawnerBlockEntityRenderer;
import net.minecraft.client.render.block.entity.PistonBlockEntityRenderer;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.block.entity.state.MobSpawnerBlockEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.entity.PooledState;

@Mixin(BlockEntityRenderManager.class)
public class BlockEntityRenderStatePoolMixin {
	@WrapOperation(method = "getRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/render/block/entity/BlockEntityRenderer;createRenderState()Lnet/minecraft/client/render/block/entity/state/BlockEntityRenderState;"))
	private BlockEntityRenderState zakoopt$pooled(BlockEntityRenderer<?, ?> renderer, Operation<BlockEntityRenderState> original,
												  @Local(argsOnly = true) BlockEntity blockEntity) {
		Class<?> type = renderer.getClass();
		if (!Features.FEWER_ALLOCATIONS.on || type != ChestBlockEntityRenderer.class && type != MobSpawnerBlockEntityRenderer.class && type != PistonBlockEntityRenderer.class) {
			return original.call(renderer);
		}
		PooledState pooled = (PooledState) blockEntity;
		if (pooled.zakoopt$stateOwner() == renderer) {
			BlockEntityRenderState state = (BlockEntityRenderState) pooled.zakoopt$state();
			if (state instanceof MobSpawnerBlockEntityRenderState spawner) {
				spawner.displayEntityRenderState = null;
			}
			return state;
		}
		BlockEntityRenderState state = original.call(renderer);
		pooled.zakoopt$setState(state, renderer);
		return state;
	}
}
