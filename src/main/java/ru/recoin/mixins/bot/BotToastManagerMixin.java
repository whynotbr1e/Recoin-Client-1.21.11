package ru.recoin.mixins.bot;

import net.minecraft.client.toast.Toast;
import net.minecraft.client.toast.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(ToastManager.class)
public class BotToastManagerMixin {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void recoin$botToast(Toast toast, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }
}
