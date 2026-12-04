package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.entity.PooledState;

@Mixin(EntityRenderer.class)
public abstract class EntityRenderStatePoolMixin {
	@WrapOperation(method = "getAndUpdateRenderState(Lnet/minecraft/entity/Entity;F)Lnet/minecraft/client/render/entity/state/EntityRenderState;",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/EntityRenderer;createRenderState()Lnet/minecraft/client/render/entity/state/EntityRenderState;"))
	private EntityRenderState zakoopt$pooled(EntityRenderer<?, ?> self, Operation<EntityRenderState> original, @Local(argsOnly = true) Entity entity) {
		if (!Features.STATE_POOL.on) {
			return original.call(self);
		}
		PooledState pooled = (PooledState) entity;
		if (pooled.zakoopt$stateOwner() == self) {
			return (EntityRenderState) pooled.zakoopt$state();
		}
		EntityRenderState state = original.call(self);
		pooled.zakoopt$setState(state, self);
		return state;
	}
}
