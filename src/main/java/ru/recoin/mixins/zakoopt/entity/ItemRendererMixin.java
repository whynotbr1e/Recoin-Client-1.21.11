package ru.recoin.mixins.zakoopt.entity;

import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import ru.recoin.api.mods.zakoopt.entity.ItemLod;

@Mixin(ItemRenderer.class)
public class ItemRendererMixin {
	@ModifyVariable(method = "renderItem", at = @At("HEAD"), argsOnly = true)
	private static List<BakedQuad> zakoopt$lod(List<BakedQuad> quads, ItemDisplayContext context, MatrixStack poseStack) {
		if (context.isFirstPerson() || context == ItemDisplayContext.GUI || !ItemLod.enabled()) {
			return quads;
		}
		Matrix4f m = poseStack.peek().getPositionMatrix();
		float dSq = m.m30() * m.m30() + m.m31() * m.m31() + m.m32() * m.m32();
		return dSq > ItemLod.distanceSq() ? ItemLod.flat(quads) : quads;
	}
}
