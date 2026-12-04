package ru.recoin.mixins;

import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.system.sound.SoundManager;

@Mixin(ClickableWidget.class)
public abstract class ClickableWidgetMixin {
    @Inject(method = "playDownSound", at = @At("HEAD"), cancellable = true, require = 0)
    private void recoin$interfaceClickSound(CallbackInfo ci) {
        if (SoundManager.playInterfaceClickSound()) ci.cancel();
    }
}
