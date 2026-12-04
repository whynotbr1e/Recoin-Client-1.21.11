package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.screens.mainmenu.RecoinMainMenuScreen;

@Mixin(InactivityFpsLimiter.class)
public abstract class InactivityFpsLimiterMixin {
    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void recoin$useConfiguredFpsInMainMenu(CallbackInfoReturnable<Integer> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        InactivityFpsLimiter limiter = (InactivityFpsLimiter) (Object) this;
        if (RecoinMainMenuScreen.isRecoinMenu(client.currentScreen)
                && limiter.getLimitReason() == InactivityFpsLimiter.LimitReason.OUT_OF_LEVEL_MENU) {
            cir.setReturnValue(client.options.getMaxFps().getValue());
        }
    }
}
