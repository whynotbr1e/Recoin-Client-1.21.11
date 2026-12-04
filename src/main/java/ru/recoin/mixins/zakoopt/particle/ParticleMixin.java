package ru.recoin.mixins.zakoopt.particle;

import ru.recoin.api.mods.zakoopt.feature.Features;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.AscendingParticle;
import net.minecraft.client.particle.BubbleColumnUpParticle;
import net.minecraft.client.particle.CampfireSmokeParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Particle.class)
public class ParticleMixin {
	@Shadow
	@Final
	protected ClientWorld world;

	@Shadow
	protected boolean collidesWithWorld;
	@Shadow
	protected double x;
	@Shadow
	protected double y;
	@Shadow
	protected double z;

	@Unique
	private boolean zakoopt$physicsBefore;
	@Unique
	private long zakoopt$lightTick = Long.MIN_VALUE;
	@Unique
	private Integer zakoopt$light;

	@Inject(method = "getBrightness", at = @At("HEAD"), cancellable = true)
	private void zakoopt$cachedLight(float partialTick, CallbackInfoReturnable<Integer> cir) {
		if (zakoopt$lightTick == world.getTime() && Features.PARTICLE_LIGHT.on) {
			cir.setReturnValue(zakoopt$light);
		}
	}

	@Inject(method = "getBrightness", at = @At("RETURN"))
	private void zakoopt$storeLight(float partialTick, CallbackInfoReturnable<Integer> cir) {
		zakoopt$light = cir.getReturnValue();
		zakoopt$lightTick = world.getTime();
	}

	@Inject(method = "move(DDD)V", at = @At("HEAD"))
	private void zakoopt$cheapPhysics(double dx, double dy, double dz, CallbackInfo ci) {
		zakoopt$physicsBefore = collidesWithWorld;
		if (collidesWithWorld && Features.PARTICLE_PHYSICS.on && zakoopt$skipCollision()) {
			collidesWithWorld = false;
		}
	}

	@Inject(method = "move(DDD)V", at = @At("RETURN"))
	private void zakoopt$restorePhysics(double dx, double dy, double dz, CallbackInfo ci) {
		collidesWithWorld = zakoopt$physicsBefore;
	}

	@Unique
	private boolean zakoopt$skipCollision() {
		Object self = this;
		if (self instanceof AscendingParticle || self instanceof CampfireSmokeParticle || self instanceof BubbleColumnUpParticle) {
			return true;
		}
		Vec3d cam = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
		double ddx = x - cam.x, ddy = y - cam.y, ddz = z - cam.z;
		return ddx * ddx + ddy * ddy + ddz * ddz > 16 * 16;
	}
}
