package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.resource.ResourceReload;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.render.LoadingScreenRenderer;

@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private ResourceReload reload;
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Shadow private long reloadStartTime;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recoin$renderLoading(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!LoadingScreenRenderer.prepare()) return;
        long now = Util.getMeasuringTimeMs();
        if (reloading && reloadStartTime == -1L) reloadStartTime = now;
        float complete = reloadCompleteTime < 0L ? -1.0F : (now - reloadCompleteTime) / 1000.0F;
        float entering = reloadStartTime < 0L ? 1.0F : MathHelper.clamp((now - reloadStartTime) / 850.0F, 0.0F, 1.0F);
        if (complete >= 1.0F || reloading && entering < 1.0F) {
            if (client.currentScreen != null) {
                client.currentScreen.renderWithTooltip(context, mouseX, mouseY, delta);
            } else {
                client.inGameHud.renderDeferredSubtitles();
            }
        }
        float easedEntering = entering * entering * (3.0F - 2.0F * entering);
        float leaving = MathHelper.clamp(complete - 1.0F, 0.0F, 1.0F);
        float easedLeaving = leaving * leaving * (3.0F - 2.0F * leaving);
        float opacity = complete >= 1.0F ? 1.0F - easedLeaving : reloading ? easedEntering : 1.0F;
        progress = MathHelper.clamp(MathHelper.lerp(0.1F, progress, reload.getProgress()), 0.0F, 1.0F);
        LoadingScreenRenderer.draw(context, opacity, complete >= 0.0F ? 1.0F : progress);
        if (complete >= 2.0F) client.setOverlay(null);
        ci.cancel();
    }
}
