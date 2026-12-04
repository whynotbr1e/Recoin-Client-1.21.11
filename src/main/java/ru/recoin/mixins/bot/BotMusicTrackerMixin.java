package ru.recoin.mixins.bot;

import net.minecraft.client.sound.MusicTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(MusicTracker.class)
public class BotMusicTrackerMixin {
    @Inject(method = "stop()V", at = @At("HEAD"), cancellable = true)
    private void recoin$botStopMusic(CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }
}
