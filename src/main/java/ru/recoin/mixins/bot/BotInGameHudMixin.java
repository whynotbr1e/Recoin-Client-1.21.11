package ru.recoin.mixins.bot;

import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(InGameHud.class)
public class BotInGameHudMixin {
    @Inject(method = "setOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void recoin$botOverlay(Text message, boolean tinted, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }

    @Inject(method = "setRecordPlayingOverlay", at = @At("HEAD"), cancellable = true)
    private void recoin$botRecord(Text description, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }

    @Inject(method = "setTitle", at = @At("HEAD"), cancellable = true)
    private void recoin$botTitle(Text title, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }

    @Inject(method = "setSubtitle", at = @At("HEAD"), cancellable = true)
    private void recoin$botSubtitle(Text subtitle, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }

    @Inject(method = "setTitleTicks", at = @At("HEAD"), cancellable = true)
    private void recoin$botTitleTicks(int fadeIn, int stay, int fadeOut, CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }

    @Inject(method = "clearTitle", at = @At("HEAD"), cancellable = true)
    private void recoin$botClearTitle(CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }

    @Inject(method = "clear", at = @At("HEAD"), cancellable = true)
    private void recoin$botClear(CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }
}
