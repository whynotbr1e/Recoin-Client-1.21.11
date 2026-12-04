package ru.recoin.mixins.zakoopt.entity;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(Model.class)
public class ModelResetPoseMixin {
	@Shadow
	@Final
	private List<ModelPart> parts;

	@Overwrite
	public final void resetTransforms() {
		List<ModelPart> parts = this.parts;
		for (int i = 0, n = parts.size(); i < n; i++) {
			parts.get(i).resetTransform();
		}
	}
}
