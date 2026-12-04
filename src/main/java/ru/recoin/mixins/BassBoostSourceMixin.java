package ru.recoin.mixins;

import net.minecraft.client.sound.Source;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.BassBoost;

@Mixin(Source.class)
public abstract class BassBoostSourceMixin {
    @Shadow @Final private int pointer;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void recoin$registerBassBoostSource(int pointer, CallbackInfo ci) {
        BassBoost.registerSource(pointer);
    }

    @Inject(method = "play", at = @At("HEAD"))
    private void recoin$applyBassBoost(CallbackInfo ci) {
        BassBoost.syncSource(pointer);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void recoin$syncBassBoost(CallbackInfo ci) {
        BassBoost.syncSource(pointer);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void recoin$releaseBassBoost(CallbackInfo ci) {
        BassBoost.releaseSource(pointer);
    }
}
