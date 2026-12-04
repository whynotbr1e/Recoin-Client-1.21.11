package ru.recoin.mixins.zakoopt.particle;

import net.minecraft.client.particle.BillboardParticleSubmittable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.client.particle.BillboardParticleSubmittable$Vertices")
public interface QuadParticleStorageInvoker {
	@Invoker("render")
	void zakoopt$forEach(BillboardParticleSubmittable.Consumer consumer);

	@Invoker("increaseCapacity")
	void zakoopt$grow();

	@Accessor("maxVertices")
	int zakoopt$capacity();

	@Accessor("floatData")
	float[] zakoopt$floats();

	@Accessor("intData")
	int[] zakoopt$ints();

	@Accessor("nextVertexIndex")
	int zakoopt$count();

	@Accessor("nextVertexIndex")
	void zakoopt$setCount(int count);
}
