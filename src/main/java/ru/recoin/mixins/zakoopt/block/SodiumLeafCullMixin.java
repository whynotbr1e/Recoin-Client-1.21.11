package ru.recoin.mixins.zakoopt.block;

import net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.mods.zakoopt.block.LeafCulling;
import ru.recoin.api.mods.zakoopt.feature.Features;

@Mixin(value = AbstractBlockRenderContext.class, remap = false)
public abstract class SodiumLeafCullMixin {
	@Shadow
	protected LevelSlice slice;
	@Shadow
	protected BlockState state;
	@Shadow
	protected BlockPos pos;

	@Inject(require = 0, method = "shouldDrawSide", at = @At("HEAD"), cancellable = true)
	private void zakoopt$innerLeaves(Direction facing, CallbackInfoReturnable<Boolean> cir) {
		if (Features.LEAF_CULL.on && slice != null && LeafCulling.hidden(state, slice, pos, facing)) {
			cir.setReturnValue(false);
		}
	}
}
