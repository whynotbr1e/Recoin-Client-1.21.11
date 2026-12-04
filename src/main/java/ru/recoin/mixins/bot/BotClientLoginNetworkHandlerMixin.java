package ru.recoin.mixins.bot;

import net.minecraft.client.network.ClientLoginNetworkHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSession;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.bot.BotConnectionOwner;

@Mixin(ClientLoginNetworkHandler.class)
public class BotClientLoginNetworkHandlerMixin implements BotConnectionOwner {
    @Shadow @Final private ClientConnection connection;

    @Override
    public ClientConnection recoin$botConnection() { return connection; }

    @Inject(method = "onDisconnected", at = @At("HEAD"), cancellable = true)
    private void recoin$botDisconnected(DisconnectionInfo info, CallbackInfo ci) {
        BotSession session = BotSessions.backgroundSessionOf((ClientLoginNetworkHandler) (Object) this);
        if (session == null) return;
        BotSessions.onBackgroundDisconnected(session, info);
        ci.cancel();
    }
}
