package ru.recoin.mixins.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VertexConsumerProvider.Immediate.class)
public class BufferSourceMixin {
	@ModifyExpressionValue(method = "draw(Lnet/minecraft/client/render/RenderLayer;Lnet/minecraft/client/render/BufferBuilder;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RenderLayer;isTranslucent()Z"))
	private boolean zakoopt$skipEntitySort(boolean sort, RenderLayer renderType) {
		if (!sort) {
			return false;
		}
		String name = ((RenderTypeAccessor) renderType).zakoopt$name();
		return !(Features.NO_ENTITY_SORT.on && "entity_translucent".equals(name) || Features.NO_ITEM_SORT.on && "item_entity_translucent_cull".equals(name));
	}
}
