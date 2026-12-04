package ru.recoin.mixins.zakoopt.particle;

import net.minecraft.client.particle.BillboardParticleSubmittable;
import net.minecraft.client.render.command.LayeredCustomCommandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.mods.zakoopt.particle.ParallelParticleVertices;

@Mixin(BillboardParticleSubmittable.class)
public class QuadParticleRenderStateMixin {
	@Inject(method = "submit", at = @At("HEAD"), cancellable = true)
	private void zakoopt$parallelVertices(LayeredCustomCommandRenderer.VerticesCache cache, CallbackInfoReturnable<BillboardParticleSubmittable.Buffers> cir) {
		BillboardParticleSubmittable.Buffers prepared = ParallelParticleVertices.prepare((BillboardParticleSubmittable) (Object) this, cache);
		if (prepared != null) {
			cir.setReturnValue(prepared);
		}
	}
}
