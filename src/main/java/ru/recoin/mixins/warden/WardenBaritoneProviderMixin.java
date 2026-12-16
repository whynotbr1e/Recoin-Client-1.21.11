package ru.recoin.mixins.warden;

import baritone.api.IBaritone;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.warden.navigation.WardenBaritone;

import java.util.List;

@Mixin(targets = "baritone.BaritoneProvider", remap = false)
public abstract class WardenBaritoneProviderMixin {
    @Inject(method = "getPrimaryBaritone", at = @At("HEAD"), cancellable = true)
    private void recoin$primary(CallbackInfoReturnable<IBaritone> callback) {
        WardenBaritone.Context context = WardenBaritone.current();
        if (context != null) callback.setReturnValue(context.baritone);
    }

    @Inject(method = "getAllBaritones", at = @At("RETURN"), cancellable = true)
    private void recoin$all(CallbackInfoReturnable<List<IBaritone>> callback) {
        callback.setReturnValue(WardenBaritone.all(callback.getReturnValue()));
    }
}
