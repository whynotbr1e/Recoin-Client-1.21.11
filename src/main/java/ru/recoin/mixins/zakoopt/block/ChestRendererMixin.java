package ru.recoin.mixins.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoubleBlockProperties;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LidOpenable;
import net.minecraft.client.render.block.entity.ChestBlockEntityRenderer;
import net.minecraft.client.render.block.entity.LightmapCoordinatesRetriever;
import net.minecraft.client.render.block.entity.state.ChestBlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.block.CachedLight;
import ru.recoin.api.mods.zakoopt.block.ChestFunctions;
import ru.recoin.api.mods.zakoopt.block.TickCached;

@Mixin(ChestBlockEntityRenderer.class)
public class ChestRendererMixin {
	@Unique
	private static final String EXTRACT = "updateRenderState(Lnet/minecraft/block/entity/BlockEntity;Lnet/minecraft/client/render/block/entity/state/ChestBlockEntityRenderState;FLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V";

	@WrapOperation(method = "updateRenderState(Lnet/minecraft/block/entity/BlockEntity;Lnet/minecraft/client/render/block/entity/state/ChestBlockEntityRenderState;FLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/block/ChestBlock;getBlockEntitySource(Lnet/minecraft/block/BlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraft/block/DoubleBlockProperties$PropertySource;"))
	private DoubleBlockProperties.PropertySource<?> zakoopt$cachedCombine(ChestBlock block, BlockState state, World level, BlockPos pos, boolean ignoreBlocked,
																			Operation<DoubleBlockProperties.PropertySource<?>> original,
																			BlockEntity blockEntity, ChestBlockEntityRenderState renderState, float partialTick, Vec3d camera,
																			ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		if (!Features.BLOCK_ENTITY_CACHE.on) {
			return original.call(block, state, level, pos, ignoreBlocked);
		}
		TickCached cache = (TickCached) blockEntity;
		long tick = level.getTime();
		if (cache.zakoopt$cachedTick() != tick || cache.zakoopt$cached() == null) {
			cache.zakoopt$setCached(original.call(block, state, level, pos, ignoreBlocked), tick);
		}
		return (DoubleBlockProperties.PropertySource<?>) cache.zakoopt$cached();
	}

	@WrapOperation(method = "updateRenderState(Lnet/minecraft/block/entity/BlockEntity;Lnet/minecraft/client/render/block/entity/state/ChestBlockEntityRenderState;FLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V",
			at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/ints/Int2IntFunction;applyAsInt(I)I"))
	private int zakoopt$cachedPairLight(Int2IntFunction combiner, int light, Operation<Integer> original,
										BlockEntity blockEntity, ChestBlockEntityRenderState renderState, float partialTick, Vec3d camera,
										ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		World level = blockEntity.getWorld();
		if (!Features.MICRO_OPTS.stableResults || level == null) {
			return original.call(combiner, light);
		}
		CachedLight cache = (CachedLight) blockEntity;
		long tick = level.getTime();
		if (cache.zakoopt$pairLightTick() != tick) {
			cache.zakoopt$setPairLight(original.call(combiner, light), tick);
		}
		return cache.zakoopt$pairLight();
	}

	@Unique
	private static final Float ZAKOOPT$SHUT = 0.0F;

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Ljava/lang/Float;valueOf(F)Ljava/lang/Float;"))
	private Float zakoopt$lid(float value, Operation<Float> original) {
		return value == 0.0F && Features.FEWER_ALLOCATIONS.on ? ZAKOOPT$SHUT : original.call(value);
	}

	@Unique
	private static final Quaternionf ZAKOOPT$TURN = new Quaternionf();

	@WrapOperation(method = "render", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/RotationAxis;rotationDegrees(F)Lorg/joml/Quaternionf;"))
	private Quaternionf zakoopt$turn(RotationAxis axis, float degrees, Operation<Quaternionf> original) {
		return Features.FEWER_ALLOCATIONS.on && axis == RotationAxis.POSITIVE_Y ? ZAKOOPT$TURN.rotationY(degrees * MathHelper.RADIANS_PER_DEGREE) : original.call(axis, degrees);
	}

	@WrapOperation(method = EXTRACT, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/block/ChestBlock;getAnimationProgressRetriever(Lnet/minecraft/block/entity/LidOpenable;)Lnet/minecraft/block/DoubleBlockProperties$PropertyRetriever;"))
	private DoubleBlockProperties.PropertyRetriever<?, ?> zakoopt$openCombiner(LidOpenable lid, Operation<DoubleBlockProperties.PropertyRetriever<?, ?>> original,
																  BlockEntity blockEntity, ChestBlockEntityRenderState renderState, float partialTick, Vec3d camera,
																  ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		World level = blockEntity.getWorld();
		return Features.FEWER_ALLOCATIONS.on && level != null && ((ChestFunctions) blockEntity).zakoopt$openFn(level.getTime()) != null ? null : original.call(lid);
	}

	@WrapOperation(method = EXTRACT, at = @At(value = "NEW", target = "()Lnet/minecraft/client/render/block/entity/LightmapCoordinatesRetriever;"))
	private LightmapCoordinatesRetriever<?> zakoopt$lightCombiner(Operation<LightmapCoordinatesRetriever<?>> original,
														BlockEntity blockEntity, ChestBlockEntityRenderState renderState, float partialTick, Vec3d camera,
														ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		World level = blockEntity.getWorld();
		return Features.FEWER_ALLOCATIONS.on && level != null && ((ChestFunctions) blockEntity).zakoopt$lightFn(level.getTime()) != null ? null : original.call();
	}

	@WrapOperation(method = EXTRACT, at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/block/DoubleBlockProperties$PropertySource;apply(Lnet/minecraft/block/DoubleBlockProperties$PropertyRetriever;)Ljava/lang/Object;"))
	private Object zakoopt$openFn(DoubleBlockProperties.PropertySource<?> result, DoubleBlockProperties.PropertyRetriever<?, ?> combiner, Operation<Object> original,
								  BlockEntity blockEntity, ChestBlockEntityRenderState renderState, float partialTick, Vec3d camera,
								  ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		ChestFunctions cache = (ChestFunctions) blockEntity;
		World level = blockEntity.getWorld();
		if (combiner == null) {
			return cache.zakoopt$openFn(level.getTime());
		}
		Object fn = original.call(result, combiner);
		if (Features.FEWER_ALLOCATIONS.on && level != null) {
			cache.zakoopt$setOpenFn(fn, level.getTime());
		}
		return fn;
	}

	@WrapOperation(method = EXTRACT, at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/block/DoubleBlockProperties$PropertySource;apply(Lnet/minecraft/block/DoubleBlockProperties$PropertyRetriever;)Ljava/lang/Object;"))
	private Object zakoopt$lightFn(DoubleBlockProperties.PropertySource<?> result, DoubleBlockProperties.PropertyRetriever<?, ?> combiner, Operation<Object> original,
								   BlockEntity blockEntity, ChestBlockEntityRenderState renderState, float partialTick, Vec3d camera,
								   ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		ChestFunctions cache = (ChestFunctions) blockEntity;
		World level = blockEntity.getWorld();
		if (combiner == null) {
			return cache.zakoopt$lightFn(level.getTime());
		}
		Object fn = original.call(result, combiner);
		if (Features.FEWER_ALLOCATIONS.on && level != null) {
			cache.zakoopt$setLightFn(fn, level.getTime());
		}
		return fn;
	}
}
