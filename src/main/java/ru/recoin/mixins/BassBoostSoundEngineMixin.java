package ru.recoin.mixins;

import net.minecraft.client.sound.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.BassBoost;

@Mixin(SoundEngine.class)
public abstract class BassBoostSoundEngineMixin {
    @Inject(method = "close", at = @At("HEAD"))
    private void recoin$resetBassBoostContext(CallbackInfo ci) {
        BassBoost.resetContext();
    }
}
