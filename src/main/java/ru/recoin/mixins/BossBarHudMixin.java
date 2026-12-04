package ru.recoin.mixins;

import net.minecraft.client.gui.hud.BossBarHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.features.modules.render.NoRender;

@Mixin(BossBarHud.class)
public class BossBarHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void render(CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if ((Hud.getInstance().isState() && Hud.getInstance().interfaceSettings.isSelected("Boss Bars"))
                || (noRender.isState() && noRender.modeSetting.isSelected("Boss Bar"))) {
            ci.cancel();
        }
    }
}
