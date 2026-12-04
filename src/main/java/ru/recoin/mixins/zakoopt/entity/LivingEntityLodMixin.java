package ru.recoin.mixins.zakoopt.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.entity.EntityLod;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityLodMixin {
	@ModifyExpressionValue(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/LivingEntityRenderer;shouldRenderFeatures(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;)Z"))
	private boolean zakoopt$farLayers(boolean render, LivingEntityRenderState state) {
		return render && !(state instanceof PlayerEntityRenderState ? EntityLod.farPlayer(state.squaredDistanceToCamera) : EntityLod.far(state.squaredDistanceToCamera));
	}
}
