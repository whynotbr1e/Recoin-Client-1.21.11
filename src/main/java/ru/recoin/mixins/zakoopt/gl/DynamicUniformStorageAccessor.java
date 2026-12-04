package ru.recoin.mixins.zakoopt.gl;

import net.minecraft.client.gl.DynamicUniformStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DynamicUniformStorage.class)
public interface DynamicUniformStorageAccessor {
	@Accessor("lastWrittenValue")
	DynamicUniformStorage.Uploadable zakoopt$lastUniform();
}
