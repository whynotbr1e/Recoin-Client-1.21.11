package ru.recoin.mixins.zakoopt.entity;

import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.entity.EntityLod;

@Mixin(PlayerEntityRenderer.class)
public class AvatarLodMixin {
	@Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
	private void zakoopt$farSkinLayer(PlayerLikeEntity avatar, PlayerEntityRenderState state, float partialTick, CallbackInfo ci) {
		if (EntityLod.farPlayer(state.squaredDistanceToCamera)) {
			state.hatVisible = false;
			state.jacketVisible = false;
			state.leftPantsLegVisible = false;
			state.rightPantsLegVisible = false;
			state.leftSleeveVisible = false;
			state.rightSleeveVisible = false;
			state.capeVisible = false;
		}
	}
}
