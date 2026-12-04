package ru.recoin.mixins.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(MinecraftClient.class)
public class BotMinecraftClientMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void recoin$botScreen(Screen screen, CallbackInfo ci) {
        if (!BotSessions.isBackground()) return;
        BotSessions.setBackgroundScreen(screen);
        ci.cancel();
    }

    @Inject(method = "setScreenAndRender", at = @At("HEAD"), cancellable = true)
    private void recoin$botScreenAndRender(Screen screen, CallbackInfo ci) {
        if (!BotSessions.isBackground()) return;
        BotSessions.setBackgroundScreen(screen);
        ci.cancel();
    }

    @Inject(method = "joinWorld", at = @At("HEAD"), cancellable = true)
    private void recoin$botJoinWorld(ClientWorld world, CallbackInfo ci) {
        if (!BotSessions.isBackground()) return;
        BotSessions.onBackgroundWorld(world);
        ci.cancel();
    }

    @Inject(method = "setCameraEntity", at = @At("HEAD"), cancellable = true)
    private void recoin$botCamera(Entity entity, CallbackInfo ci) {
        if (!BotSessions.isBackground()) return;
        ((MinecraftClientBotAccessor) this).recoin$setCameraEntityField(entity);
        ci.cancel();
    }

    @Inject(method = "enterReconfiguration", at = @At("HEAD"), cancellable = true)
    private void recoin$botReconfiguration(Screen screen, CallbackInfo ci) {
        if (!BotSessions.isBackground()) return;
        BotSessions.beginBackgroundReconfiguration();
        ci.cancel();
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V", at = @At("HEAD"), cancellable = true)
    private void recoin$botDisconnect(Screen screen, boolean transferring, boolean stopSounds, CallbackInfo ci) {
        if (BotSessions.isBackground()) {
            ci.cancel();
            return;
        }
        BotSessions.onClientDisconnect();
    }

    @Inject(method = "onDisconnected", at = @At("HEAD"), cancellable = true)
    private void recoin$botOnDisconnected(CallbackInfo ci) {
        if (BotSessions.isBackground()) ci.cancel();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void recoin$tickBots(CallbackInfo ci) {
        BotSessions.tick();
    }
}
