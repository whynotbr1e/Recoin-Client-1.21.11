package ru.recoin.mixins.zakoopt.particle;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.BillboardParticleRenderer;
import net.minecraft.client.particle.BillboardParticleSubmittable;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.Submittable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.mods.zakoopt.particle.ParallelParticles;
import ru.recoin.api.mods.zakoopt.particle.ParticleLod;

@Mixin(BillboardParticleRenderer.class)
public abstract class QuadParticleGroupMixin extends ParticleRenderer<BillboardParticle> {
	@Shadow
	@Final
	BillboardParticleSubmittable submittable;

	private QuadParticleGroupMixin(ParticleManager engine) {
		super(engine);
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void zakoopt$parallel(Frustum frustum, Camera camera, float partialTick, CallbackInfoReturnable<Submittable> cir) {
		if (ParallelParticles.extract(this.particles, submittable, frustum, camera, partialTick)) {
			cir.setReturnValue(submittable);
		}
	}

	@WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Frustum;intersectPoint(DDD)Z"))
	private boolean zakoopt$lod(Frustum frustum, double x, double y, double z, Operation<Boolean> original,
								Frustum frustumArg, Camera camera, float partialTick, @Local BillboardParticle particle) {
		return original.call(frustum, x, y, z) && ParticleLod.keep(particle, x, y, z, camera.getCameraPos());
	}
}
