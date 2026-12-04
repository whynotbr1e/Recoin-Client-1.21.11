package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.SelfDestruct;
import ru.recoin.implement.screens.mainmenu.RecoinMainMenuScreen;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void recoin$openMainMenu(CallbackInfo ci) {
        if (SelfDestruct.isLocked()) return;
        ci.cancel();
        MinecraftClient.getInstance().setScreen(new RecoinMainMenuScreen());
    }
}
