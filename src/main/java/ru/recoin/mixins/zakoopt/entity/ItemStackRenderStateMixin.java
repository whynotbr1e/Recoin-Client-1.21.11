package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import ru.recoin.api.mods.zakoopt.entity.ItemBounds;

@Mixin(ItemRenderState.class)
public class ItemStackRenderStateMixin {
	@Shadow
	private int layerCount;
	@Shadow
	private ItemRenderState.LayerRenderState[] layers;
	@Shadow
	ItemDisplayContext displayContext;

	@WrapMethod(method = "getModelBoundingBox")
	private Box zakoopt$sharedBounds(Operation<Box> original) {
		if (!Features.MICRO_OPTS.sharedItemBounds || layerCount != 1) {
			return original.call();
		}
		ItemLayerAccessor layer = (ItemLayerAccessor) layers[0];
		return ItemBounds.get(layer.zakoopt$extents(), layer.zakoopt$transform(), displayContext.isLeftHand(), original::call);
	}
}
