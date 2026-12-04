package ru.recoin.mixins.zakoopt.particle;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.BillboardParticleSubmittable;

@Mixin(BillboardParticleSubmittable.class)
public interface QuadParticleRenderStateAccessor {
	@Accessor("bufferByType")
	Map<BillboardParticle.RenderType, Object> zakoopt$particles();

	@Accessor("particles")
	int zakoopt$particleCount();

	@Accessor("particles")
	void zakoopt$setParticleCount(int count);
}
