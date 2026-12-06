package ru.recoin.mixins.bot;

import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.implement.features.modules.player.KTLeave;

@Mixin(SoundManager.class)
public class BotSoundManagerMixin {
    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
            at = @At("HEAD"), cancellable = true)
    private void recoin$botSound(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> cir) {
        if (BotSessions.isBackground() || KTLeave.muteSound(sound.getId())) cir.setReturnValue(SoundSystem.PlayResult.NOT_STARTED);
        else if (ru.recoin.implement.features.modules.misc.MaceSounds.replace(sound)) {
            cir.setReturnValue(SoundSystem.PlayResult.NOT_STARTED);
        }
    }

    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;I)V", at = @At("HEAD"), cancellable = true)
    private void recoin$botDelayedSound(SoundInstance sound, int delay, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }
}
