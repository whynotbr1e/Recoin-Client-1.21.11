package ru.recoin.mixins.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.PistonBlockEntity;
import net.minecraft.client.render.block.MovingBlockRenderState;
import net.minecraft.client.render.block.entity.PistonBlockEntityRenderer;
import net.minecraft.client.render.block.entity.state.PistonBlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.block.MovingSlots;

@Mixin(PistonBlockEntityRenderer.class)
public class PistonMovingStateMixin {
	@WrapOperation(method = "updateRenderState(Lnet/minecraft/block/entity/PistonBlockEntity;Lnet/minecraft/client/render/block/entity/state/PistonBlockEntityRenderState;FLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/PistonBlockEntityRenderer;renderModel(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;Lnet/minecraft/registry/entry/RegistryEntry;Lnet/minecraft/world/World;)Lnet/minecraft/client/render/block/MovingBlockRenderState;"))
	private MovingBlockRenderState zakoopt$keptState(BlockPos pos, BlockState blockState, RegistryEntry<Biome> biome, World level, Operation<MovingBlockRenderState> original,
													 PistonBlockEntity piston, PistonBlockEntityRenderState state, float partialTick, Vec3d camera,
													 ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		if (!Features.FEWER_ALLOCATIONS.on) {
			return original.call(pos, blockState, biome, level);
		}
		int slot = state.pushedState == null ? 0 : 1;
		MovingSlots slots = (MovingSlots) piston;
		if (!(slots.zakoopt$moving(slot) instanceof MovingBlockRenderState kept)) {
			MovingBlockRenderState made = original.call(pos, blockState, biome, level);
			slots.zakoopt$setMoving(slot, made);
			return made;
		}
		kept.fallingBlockPos = pos;
		kept.entityBlockPos = pos;
		kept.blockState = blockState;
		kept.biome = biome;
		kept.world = level;
		return kept;
	}
}
