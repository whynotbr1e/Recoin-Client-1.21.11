package ru.recoin.mixins.bot;

import net.minecraft.client.network.ClientConfigurationNetworkHandler;
import net.minecraft.network.DisconnectionInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSession;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(ClientConfigurationNetworkHandler.class)
public class BotClientConfigurationNetworkHandlerMixin {
    @Inject(method = "onDisconnected", at = @At("HEAD"), cancellable = true)
    private void recoin$botDisconnected(DisconnectionInfo info, CallbackInfo ci) {
        BotSession session = BotSessions.backgroundSessionOf((ClientConfigurationNetworkHandler) (Object) this);
        if (session == null) return;
        BotSessions.onBackgroundDisconnected(session, info);
        ci.cancel();
    }
}
