package ru.recoin.mixins.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.block.entity.MobSpawnerBlockEntityRenderer;
import net.minecraft.client.render.block.entity.state.MobSpawnerBlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.block.SpawnerCache;
import ru.recoin.api.mods.zakoopt.block.SpawnerReplay;

@Mixin(MobSpawnerBlockEntityRenderer.class)
public class SpawnerRendererMixin {
	@WrapOperation(method = "updateRenderState(Lnet/minecraft/block/entity/MobSpawnerBlockEntity;Lnet/minecraft/client/render/block/entity/state/MobSpawnerBlockEntityRenderState;FLnet/minecraft/util/math/Vec3d;Lnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/TrialSpawnerBlockEntityRenderer;updateSpawnerRenderState(Lnet/minecraft/client/render/block/entity/state/MobSpawnerBlockEntityRenderState;FLnet/minecraft/entity/Entity;Lnet/minecraft/client/render/entity/EntityRenderManager;DD)V"))
	private void zakoopt$skipFarDisplayEntity(MobSpawnerBlockEntityRenderState state, float partialTick, Entity entity, EntityRenderManager dispatcher, double oSpin, double spin,
											  Operation<Void> original, MobSpawnerBlockEntity spawner, MobSpawnerBlockEntityRenderState state2, float f, Vec3d camera,
											  ModelCommandRenderer.CrumblingOverlayCommand crumbling) {
		double distSq = SpawnerReplay.distanceSq(spawner.getPos(), camera);
		if (Features.SPAWNER_CULL.on) {
			double d = Features.SPAWNER_CULL.distance;
			if (distSq > d * d) {
				state.displayEntityRenderState = null;
				return;
			}
		}
		if (entity == null || !SpawnerCache.enabled()) {
			original.call(state, partialTick, entity, dispatcher, oSpin, spin);
		} else {
			long tick = entity.getEntityWorld().getTime();
			EntityRenderState cached = SpawnerCache.get(spawner.getLogic(), tick);
			if (cached == null) {
				original.call(state, partialTick, entity, dispatcher, oSpin, spin);
				SpawnerCache.put(spawner.getLogic(), tick, state.displayEntityRenderState);
			} else {
				state.displayEntityRenderState = cached;
				cached.light = state.lightmapCoordinates;
				state.displayEntityRotation = (float) MathHelper.lerp(partialTick, oSpin, spin) * 10.0F;
				state.displayEntityScale = 0.53125F;
				float size = Math.max(entity.getWidth(), entity.getHeight());
				if (size > 1.0F) {
					state.displayEntityScale /= size;
				}
			}
		}
		if (Features.SPAWNER_REPLAY.on && distSq > SpawnerReplay.DISTANCE * SpawnerReplay.DISTANCE) {
			state.displayEntityRotation = (float) spin * 10.0F;
		}
	}

	@WrapOperation(method = "render(Lnet/minecraft/client/render/block/entity/state/MobSpawnerBlockEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/MobSpawnerBlockEntityRenderer;renderDisplayEntity(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/client/render/entity/EntityRenderManager;FFLnet/minecraft/client/render/state/CameraRenderState;)V"))
	private void zakoopt$replayFar(MatrixStack pose, OrderedRenderCommandQueue collector, EntityRenderState entity, EntityRenderManager dispatcher, float spin, float scale,
								   CameraRenderState camera, Operation<Void> original, MobSpawnerBlockEntityRenderState state) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!Features.SPAWNER_REPLAY.on || !SpawnerCache.enabled() || mc.world == null
				|| SpawnerReplay.distanceSq(state.pos, camera.pos) <= SpawnerReplay.DISTANCE * SpawnerReplay.DISTANCE) {
			original.call(pose, collector, entity, dispatcher, spin, scale, camera);
			return;
		}
		if (!SpawnerReplay.replay(entity, mc.world.getTime(), camera.pos, collector)) {
			SpawnerReplay.submit(entity, mc.world.getTime(), camera.pos, collector,
					c -> original.call(pose, c, entity, dispatcher, spin, scale, camera));
		}
	}
}
