package ru.recoin.mixins.zakoopt.entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Supplier;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.json.Transformation;

@Mixin(ItemRenderState.LayerRenderState.class)
public interface ItemLayerAccessor {
	@Accessor("vertices")
	Supplier<?> zakoopt$extents();

	@Accessor("transform")
	Transformation zakoopt$transform();
}
