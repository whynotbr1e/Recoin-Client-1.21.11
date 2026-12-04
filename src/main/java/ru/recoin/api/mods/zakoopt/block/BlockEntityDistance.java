package ru.recoin.api.mods.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import lombok.experimental.UtilityClass;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.util.math.Vec3d;

@UtilityClass
public class BlockEntityDistance {
	@SuppressWarnings({"unchecked", "rawtypes"})
	public boolean inDistance(BlockEntityRenderer renderer, BlockEntity blockEntity, Vec3d camera) {
		if (!Features.MICRO_OPTS.fewerChecks || blockEntity.getWorld() == null) {
			return renderer.isInRenderDistance(blockEntity, camera);
		}
		CachedValidity cache = (CachedValidity) blockEntity;
		long tick = blockEntity.getWorld().getTime();
		if (cache.zakoopt$distanceTick() != tick) {
			cache.zakoopt$setInDistance(renderer.isInRenderDistance(blockEntity, camera), tick);
		}
		return cache.zakoopt$inDistance();
	}

	@SuppressWarnings("rawtypes")
	public boolean culledEarly(BlockEntityRenderManager dispatcher, BlockEntity blockEntity, Vec3d camera) {
		return camera != null && culled(dispatcher.get(blockEntity), blockEntity, camera);
	}

	@SuppressWarnings("rawtypes")
	public boolean culled(BlockEntityRenderer renderer, BlockEntity blockEntity, Vec3d camera) {
		return Features.BLOCK_ENTITY_EARLY_CULL.on && renderer != null && camera != null && !inDistance(renderer, blockEntity, camera);
	}
}
