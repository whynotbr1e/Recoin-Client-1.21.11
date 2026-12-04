package ru.recoin.mixins.zakoopt.block;

import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.mods.zakoopt.block.LeafCulling;
import ru.recoin.api.mods.zakoopt.feature.Features;

@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockOcclusionCache", remap = false)
public class SodiumLeafCullOldMixin {
	@Inject(require = 0, method = "shouldDrawSide", at = @At("HEAD"), cancellable = true)
	private void zakoopt$innerLeaves(BlockState state, BlockView view, BlockPos pos, Direction facing, CallbackInfoReturnable<Boolean> cir) {
		if (Features.LEAF_CULL.on && view instanceof LevelSlice slice && LeafCulling.hidden(state, slice, pos, facing)) {
			cir.setReturnValue(false);
		}
	}
}
