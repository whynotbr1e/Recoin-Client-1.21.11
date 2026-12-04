package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.entity.CachedName;

@Mixin(EntityRenderer.class)
public class EntityRendererNameMixin {
	@WrapOperation(method = "getDisplayName", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getDisplayName()Lnet/minecraft/text/Text;"))
	private Text zakoopt$cachedName(Entity entity, Operation<Text> original) {
		if (!Features.MICRO_OPTS.fewerChecks) {
			return original.call(entity);
		}
		CachedName cache = (CachedName) entity;
		long tick = entity.getEntityWorld().getTime();
		if (cache.zakoopt$nameTick() != tick) {
			cache.zakoopt$setName(original.call(entity), tick);
		}
		return cache.zakoopt$name();
	}
}
