package ru.recoin.mixins.bot;

import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(PlayerListHud.class)
public class BotPlayerListHudMixin {
    @Inject(method = "setHeader", at = @At("HEAD"), cancellable = true)
    private void recoin$botHeader(Text header, CallbackInfo ci) {
        var session = BotSessions.contextSession();
        if (session != null) {
            session.wardenHeader = header;
            ci.cancel();
        }
    }

    @Inject(method = "setFooter", at = @At("HEAD"), cancellable = true)
    private void recoin$botFooter(Text footer, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }
}
