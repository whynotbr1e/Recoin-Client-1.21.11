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
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.render.LoadingScreenRenderer;

@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    private static final float ENTER_DURATION_MS = 150.0F;
    private static final float EXIT_DURATION_MS = 220.0F;

    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private ResourceReload reload;
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Shadow private long reloadStartTime;
    @Unique private float recoin$maxProgress;
    @Unique private long recoin$lastRenderNanos;

    @Inject(method = "isInGracePeriod", at = @At("HEAD"), cancellable = true)
    private void recoin$skipReloadGraceDelay(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recoin$renderLoading(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!LoadingScreenRenderer.prepare()) return;
        long now = Util.getMeasuringTimeMs();
        long nanoNow = System.nanoTime();
        float dt = recoin$lastRenderNanos == 0L ? 0.016F
                : MathHelper.clamp((nanoNow - recoin$lastRenderNanos) / 1_000_000_000.0F, 0.001F, 0.05F);
        recoin$lastRenderNanos = nanoNow;

        if (reloading && reloadStartTime == -1L) reloadStartTime = now;
        float complete = reloadCompleteTime < 0L ? -1.0F : (now - reloadCompleteTime) / EXIT_DURATION_MS;
        float entering = reloadStartTime < 0L ? 1.0F : MathHelper.clamp((now - reloadStartTime) / ENTER_DURATION_MS, 0.0F, 1.0F);
        if (complete >= 0.0F || reloading && entering < 1.0F) {
            if (client.currentScreen != null) {
                client.currentScreen.renderWithTooltip(context, mouseX, mouseY, delta);
            } else {
                client.inGameHud.renderDeferredSubtitles();
            }
        }
        float easedEntering = entering * entering * (3.0F - 2.0F * entering);
        float leaving = MathHelper.clamp(complete, 0.0F, 1.0F);
        float easedLeaving = leaving * leaving * (3.0F - 2.0F * leaving);
        float opacity = complete >= 0.0F ? 1.0F - easedLeaving : reloading ? easedEntering : 1.0F;

        float rawProgress = complete >= 0.0F ? 1.0F : MathHelper.clamp(reload.getProgress(), 0.0F, 1.0F);
        if (rawProgress > recoin$maxProgress) {
            recoin$maxProgress = rawProgress;
        }
        float smoothSpeed = complete >= 0.0F ? 28.0F : 12.0F;
        float blend = 1.0F - (float) Math.exp(-smoothSpeed * dt);
        float nextProgress = MathHelper.clamp(MathHelper.lerp(blend, progress, recoin$maxProgress), 0.0F, 1.0F);
        progress = Math.max(progress, nextProgress);
        if (complete >= 0.75F || (recoin$maxProgress >= 0.999F && 1.0F - progress < 0.002F)) {
            progress = 1.0F;
        }

        LoadingScreenRenderer.draw(context, opacity, progress);
        if (complete >= 1.0F) client.setOverlay(null);
        ci.cancel();
    }
}
