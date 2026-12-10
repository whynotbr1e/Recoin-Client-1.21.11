package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.features.modules.misc.WardenFly;
import ru.recoin.implement.screens.mainmenu.RecoinMainMenuScreen;

@Mixin(InactivityFpsLimiter.class)
public abstract class InactivityFpsLimiterMixin {
    private static final int BACKGROUND_FARM_FPS = 30;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void recoin$useConfiguredFpsInMainMenu(CallbackInfoReturnable<Integer> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        InactivityFpsLimiter limiter = (InactivityFpsLimiter) (Object) this;
        if (limiter.getLimitReason() == InactivityFpsLimiter.LimitReason.OUT_OF_LEVEL_MENU
                && (RecoinMainMenuScreen.isRecoinMenu(client.currentScreen)
                || client.getOverlay() instanceof SplashOverlay
                || client.currentScreen instanceof LevelLoadingScreen)) {
            cir.setReturnValue(client.options.getMaxFps().getValue());
        }
    }

    @Inject(method = "update", at = @At("RETURN"), cancellable = true)
    private void recoin$keepWardenFlyTicking(CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValueI() >= BACKGROUND_FARM_FPS) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if ((!client.isWindowFocused() || client.getWindow().isMinimized())
                && WardenFly.shouldKeepRunningInBackground(client)) {
            cir.setReturnValue(BACKGROUND_FARM_FPS);
        }
    }
}
