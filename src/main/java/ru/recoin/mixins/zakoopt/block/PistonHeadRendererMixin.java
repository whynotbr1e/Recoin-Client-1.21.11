package ru.recoin.mixins.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.entity.PistonBlockEntity;
import net.minecraft.client.render.block.entity.PistonBlockEntityRenderer;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.block.TickCached;

@Mixin(PistonBlockEntityRenderer.class)
public class PistonHeadRendererMixin {
	@WrapOperation(method = "updateRenderState(Lnet/minecraft/block/entity/PistonBlockEntity;Lnet/minecraft/client/render/block/entity/state/PistonBlockEntityRenderState;FLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBiome(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/registry/entry/RegistryEntry;"))
	@SuppressWarnings("unchecked")
	private RegistryEntry<Biome> zakoopt$cachedBiome(World level, BlockPos pos, Operation<RegistryEntry<Biome>> original, PistonBlockEntity blockEntity) {
		if (!Features.LOOKUP_CACHES.on) {
			return original.call(level, pos);
		}
		TickCached cache = (TickCached) blockEntity;
		if (cache.zakoopt$cached() == null) {
			cache.zakoopt$setCached(original.call(level, pos), 0);
		}
		return (RegistryEntry<Biome>) cache.zakoopt$cached();
	}
}
