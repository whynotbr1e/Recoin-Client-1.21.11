package ru.recoin.mixins;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.features.modules.render.Particles;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.features.modules.render.NoRender;

@Mixin(ParticleManager.class)
public class SculkParticleManagerMixin {
    @Inject(method = "addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;I)V",
            at = @At("HEAD"), cancellable = true)
    private void recoin$replaceTotem(Entity entity, ParticleEffect effect, int maxAge, CallbackInfo ci) {
        if (effect.getType() != ParticleTypes.TOTEM_OF_UNDYING) return;
        Particles particles = Instance.get(Particles.class);
        if (particles != null && particles.replacesTotem(entity)) ci.cancel();
    }

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("HEAD"), cancellable = true)
    private void recoin$hideSculkParticles(ParticleEffect effect, double x, double y, double z,
                                          double vx, double vy, double vz, CallbackInfoReturnable<Particle> cir) {
        var module = NoRender.getInstance();
        if (module == null || !module.isState() || !module.modeSetting.isSelected("Sculk Particles")) return;
        var type = effect.getType();
        if (type == ParticleTypes.SCULK_CHARGE || type == ParticleTypes.SCULK_CHARGE_POP
                || type == ParticleTypes.SCULK_SOUL || type == ParticleTypes.VIBRATION
                || type == ParticleTypes.SHRIEK) cir.setReturnValue(null);
    }
}
