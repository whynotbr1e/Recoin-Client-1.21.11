package ru.recoin.mixins.bot;

import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.joml.Matrix4f;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.bot.BotViewRenderer;
import ru.recoin.implement.features.modules.render.NoRender;

@Mixin(GameRenderer.class)
public class BotGameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void recoin$renderBotViews(RenderTickCounter ticks, boolean tick, CallbackInfo ci) {
        BotViewRenderer.update(ticks);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void recoin$closeBotViews(CallbackInfo ci) {
        BotViewRenderer.close();
    }

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void recoin$skipPreviewHand(CallbackInfo ci) {
        if (BotViewRenderer.isRendering()) ci.cancel();
    }

    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getBasicProjectionMatrix", at = @At("RETURN"))
    private Matrix4f recoin$previewAspect(Matrix4f projection) {
        if (BotViewRenderer.isRendering()) {
            projection.m00(projection.m11() * BotViewRenderer.HEIGHT / BotViewRenderer.WIDTH);
        }
        return projection;
    }

    @Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true)
    private void recoin$botFloatingItem(ItemStack stack, CallbackInfo ci) {
        if (BotSessions.isBackground()) {
            ci.cancel();
            return;
        }
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isState() && noRender.modeSetting.isSelected("Totem")) ci.cancel();
    }
}
