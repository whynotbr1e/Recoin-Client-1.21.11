package celestial.mixin;

import celestial.CelestialClient;
import celestial.modules.render.RenderModules;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "bobViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void celestial$noHurtCam(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        RenderModules.NoRender nr = CelestialClient.INSTANCE.moduleManager.get(RenderModules.NoRender.class);
        if (nr != null && nr.hide("Тряска камеры")) ci.cancel();
    }

    @Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true)
    private void celestial$noTotemAnim(ItemStack floatingItem, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        RenderModules.NoRender nr = CelestialClient.INSTANCE.moduleManager.get(RenderModules.NoRender.class);
        if (nr != null && nr.hide("Эффект тотема")) ci.cancel();
    }
}
