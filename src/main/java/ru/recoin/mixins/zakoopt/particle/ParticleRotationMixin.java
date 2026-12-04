package ru.recoin.mixins.zakoopt.particle;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.particle.BillboardParticle;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BillboardParticle.class)
public class ParticleRotationMixin {
	@Unique
	private static final Quaternionf ZAKOOPT$FACING = new Quaternionf();

	@WrapOperation(method = "render(Lnet/minecraft/client/particle/BillboardParticleSubmittable;Lnet/minecraft/client/render/Camera;F)V", at = @At(value = "NEW", target = "()Lorg/joml/Quaternionf;"))
	private Quaternionf zakoopt$facing(Operation<Quaternionf> original) {
		return Features.FEWER_ALLOCATIONS.on && RenderSystem.isOnRenderThread() ? ZAKOOPT$FACING.identity() : original.call();
	}
}
