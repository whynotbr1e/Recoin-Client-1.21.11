package ru.recoin.mixins.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.block.CachedValidity;

@Mixin(BlockEntityRenderManager.class)
public class BlockEntityRenderDispatcherMixin {
	@WrapOperation(method = "getRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/entity/BlockEntityType;supports(Lnet/minecraft/block/BlockState;)Z"))
	private boolean zakoopt$cachedValid(BlockEntityType<?> type, BlockState state, Operation<Boolean> original,
										BlockEntity blockEntity, float partialTick, ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		if (!Features.SIGN_CACHE.on) {
			return original.call(type, state);
		}
		CachedValidity cache = (CachedValidity) blockEntity;
		if (cache.zakoopt$validState() != state) {
			cache.zakoopt$setValid(state, original.call(type, state));
		}
		return cache.zakoopt$valid();
	}

	@WrapOperation(method = "getRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/BlockEntityRenderer;isInRenderDistance(Lnet/minecraft/block/entity/BlockEntity;Lnet/minecraft/util/math/Vec3d;)Z"))
	private boolean zakoopt$cachedDistance(BlockEntityRenderer<BlockEntity, ?> renderer, BlockEntity blockEntity, Vec3d camera, Operation<Boolean> original) {
		if (!Features.MICRO_OPTS.fewerChecks || blockEntity.getWorld() == null) {
			return original.call(renderer, blockEntity, camera);
		}
		CachedValidity cache = (CachedValidity) blockEntity;
		long tick = blockEntity.getWorld().getTime();
		if (cache.zakoopt$distanceTick() != tick) {
			cache.zakoopt$setInDistance(original.call(renderer, blockEntity, camera), tick);
		}
		return cache.zakoopt$inDistance();
	}
}
