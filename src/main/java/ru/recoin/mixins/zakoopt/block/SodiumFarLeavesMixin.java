package ru.recoin.mixins.zakoopt.block;

import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.block.FarLeaves;

@Mixin(value = BlockRenderer.class, remap = false, priority = 1100)
public class SodiumFarLeavesMixin {
	@Unique
	private BlockState zakoopt$state;
	@Unique
	private BlockPos zakoopt$pos;
	@Unique
	private final FarLeaves.Section zakoopt$section = new FarLeaves.Section();

	@Inject(require = 0, method = "renderModel", at = @At("HEAD"), cancellable = true)
	private void zakoopt$block(CallbackInfo ci, @Local(argsOnly = true) BlockState state, @Local(argsOnly = true, ordinal = 0) BlockPos pos) {
		zakoopt$state = state;
		zakoopt$pos = pos;
		if (FarLeaves.hidePlant(zakoopt$section, state, pos)) {
			ci.cancel();
		}
	}

	@ModifyArg(require = 0, method = "processQuad", at = @At(value = "INVOKE",
			target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/DefaultMaterials;forChunkLayer(Lnet/minecraft/client/render/BlockRenderLayer;)Lnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;"))
	private BlockRenderLayer zakoopt$farLeaves(BlockRenderLayer layer) {
		return FarLeaves.type(zakoopt$section, zakoopt$state, zakoopt$pos, layer);
	}
}
