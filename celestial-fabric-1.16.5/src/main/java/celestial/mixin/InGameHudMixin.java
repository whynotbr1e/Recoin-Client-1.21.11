package celestial.mixin;

import celestial.CelestialClient;
import celestial.modules.render.Crosshair;
import celestial.modules.render.RenderModules;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void celestial$crosshair(MatrixStack matrices, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        Crosshair ch = CelestialClient.INSTANCE.moduleManager.get(Crosshair.class);
        if (ch != null && ch.renderCustomCrosshair(matrices)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPumpkinOverlay", at = @At("HEAD"), cancellable = true)
    private void celestial$pumpkin(CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        RenderModules.NoRender nr = CelestialClient.INSTANCE.moduleManager.get(RenderModules.NoRender.class);
        if (nr != null && nr.hide("Тыква")) ci.cancel();
    }
}
