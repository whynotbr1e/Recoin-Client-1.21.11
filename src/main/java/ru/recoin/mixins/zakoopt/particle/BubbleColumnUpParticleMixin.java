package ru.recoin.mixins.zakoopt.particle;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.particle.BubbleColumnUpParticle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.lang.ref.WeakReference;

@Mixin(BubbleColumnUpParticle.class)
public class BubbleColumnUpParticleMixin {
	@Unique
	private static final Long2ObjectOpenHashMap<FluidState> zakoopt$fluids = new Long2ObjectOpenHashMap<>();
	@Unique
	private static long zakoopt$tick = Long.MIN_VALUE;
	@Unique
	private static WeakReference<ClientWorld> zakoopt$level = new WeakReference<>(null);

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;getFluidState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/fluid/FluidState;"))
	private FluidState zakoopt$cachedFluid(ClientWorld level, BlockPos pos, Operation<FluidState> original) {
		if (!Features.MICRO_OPTS.on) {
			return original.call(level, pos);
		}
		long tick = level.getTime();
		if (tick != zakoopt$tick || level != zakoopt$level.get()) {
			zakoopt$fluids.clear();
			zakoopt$tick = tick;
			zakoopt$level = new WeakReference<>(level);
		}
		long key = pos.asLong();
		FluidState fluid = zakoopt$fluids.get(key);
		if (fluid == null) {
			fluid = original.call(level, pos);
			zakoopt$fluids.put(key, fluid);
		}
		return fluid;
	}
}
