package ru.recoin.mixins.zakoopt.gl;

import net.minecraft.client.render.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderLayer.class)
public interface RenderTypeAccessor {
	@Accessor("name")
	String zakoopt$name();
}
