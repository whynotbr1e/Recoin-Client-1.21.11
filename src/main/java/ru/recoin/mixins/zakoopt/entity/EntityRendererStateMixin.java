package ru.recoin.mixins.zakoopt.entity;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.entity.StateEntity;

@Mixin(EntityRenderer.class)
public class EntityRendererStateMixin {
	@ModifyReturnValue(method = "getAndUpdateRenderState(Lnet/minecraft/entity/Entity;F)Lnet/minecraft/client/render/entity/state/EntityRenderState;", at = @At("RETURN"))
	private EntityRenderState zakoopt$rememberEntity(EntityRenderState state, @Local(argsOnly = true) Entity entity) {
		((StateEntity) state).zakoopt$entity(entity);
		return state;
	}
}
