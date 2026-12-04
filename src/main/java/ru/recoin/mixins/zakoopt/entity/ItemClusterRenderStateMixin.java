package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.entity.state.ItemStackEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStackEntityRenderState.class)
public class ItemClusterRenderStateMixin {
	@ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/state/ItemStackEntityRenderState;getRenderedAmount(I)I"))
	private int zakoopt$singleCopy(int copies) {
		return Features.ITEM_SINGLE_COPY.on ? 1 : copies;
	}
}
