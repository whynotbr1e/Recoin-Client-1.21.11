package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.mods.zakoopt.entity.CachedRenderer;

import java.util.Map;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;

@Mixin(EntityRenderManager.class)
public abstract class EntityRendererLookupMixin {
	@Shadow
	private Map<EntityType<?>, EntityRenderer<?, ?>> renderers;

	@Inject(method = "getRenderer(Lnet/minecraft/entity/Entity;)Lnet/minecraft/client/render/entity/EntityRenderer;", at = @At("HEAD"), cancellable = true)
	@SuppressWarnings("unchecked")
	private void zakoopt$cached(Entity entity, CallbackInfoReturnable<EntityRenderer<?, ?>> cir) {
		if (Features.LOOKUP_CACHES.on && ((CachedRenderer) entity).zakoopt$rendererMap() == renderers) {
			cir.setReturnValue((EntityRenderer<?, ?>) ((CachedRenderer) entity).zakoopt$renderer());
		}
	}

	@Inject(method = "getRenderer(Lnet/minecraft/entity/Entity;)Lnet/minecraft/client/render/entity/EntityRenderer;", at = @At("RETURN"))
	private void zakoopt$keep(Entity entity, CallbackInfoReturnable<EntityRenderer<?, ?>> cir) {
		if (Features.LOOKUP_CACHES.on && renderers.get(entity.getType()) == cir.getReturnValue()) {
			((CachedRenderer) entity).zakoopt$setRenderer(cir.getReturnValue(), renderers);
		}
	}
}
