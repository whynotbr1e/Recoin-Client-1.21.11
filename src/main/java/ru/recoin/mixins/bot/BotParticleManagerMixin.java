package ru.recoin.mixins.bot;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(ParticleManager.class)
public class BotParticleManagerMixin {
    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"), cancellable = true)
    private void recoin$botParticle(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz,
                                    CallbackInfoReturnable<Particle> cir) {
        if (BotSessions.isBackground()) cir.setReturnValue(null);
    }

    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void recoin$botParticleInstance(Particle particle, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }

    @Inject(method = "addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;)V",
            at = @At("HEAD"), cancellable = true)
    private void recoin$botEmitter(Entity entity, ParticleEffect effect, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }

    @Inject(method = "addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;I)V",
            at = @At("HEAD"), cancellable = true)
    private void recoin$botTimedEmitter(Entity entity, ParticleEffect effect, int maxAge, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }
}
