package ru.recoin.mixins.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.block.CachedLight;

@Mixin(BlockEntityRenderState.class)
public class BlockEntityRenderStateMixin {
	@WrapOperation(method = "updateBlockEntityRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;getLightmapCoordinates(Lnet/minecraft/world/BlockRenderView;Lnet/minecraft/util/math/BlockPos;)I"))
	private static int zakoopt$cachedLight(BlockRenderView level, BlockPos pos, Operation<Integer> original,
										   BlockEntity blockEntity, BlockEntityRenderState state, ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		if (!Features.LOOKUP_CACHES.on || !(level instanceof World world)) {
			return original.call(level, pos);
		}
		CachedLight cache = (CachedLight) blockEntity;
		long tick = world.getTime();
		if (cache.zakoopt$lightTick() != tick) {
			cache.zakoopt$setLight(original.call(level, pos), tick);
		}
		return cache.zakoopt$light();
	}
}
