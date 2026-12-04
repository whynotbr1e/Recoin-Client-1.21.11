package ru.recoin.mixins.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.bot.BotViewRenderer;

@Mixin(value = WorldRenderer.class, priority = 2000)
public class BotWorldRendererMixin {
    @Shadow private ClientWorld world;

    @Inject(method = {
            "setWorld",
            "reload()V",
            "reload(Lnet/minecraft/resource/ResourceManager;)V"
    }, at = @At("HEAD"), cancellable = true, order = 900)
    private void recoin$isolateBackgroundRenderer(CallbackInfo ci) {
        if (BotSessions.isBackground() && !BotViewRenderer.owns((WorldRenderer) (Object) this)) ci.cancel();
    }

    @Inject(method = {
            "scheduleBlockRenders",
            "scheduleBlockRerenderIfNeeded",
            "scheduleChunkRenders3x3x3",
            "scheduleChunkRenders",
            "scheduleChunkRender(III)V",
            "scheduleChunkRender(IIIZ)V",
            "onChunkUnload",
            "setBlockBreakingInfo",
            "scheduleNeighborUpdates",
            "scheduleTerrainUpdate"
    }, at = @At("HEAD"), cancellable = true, order = 900)
    private void recoin$isolateBackgroundWorld(CallbackInfo ci) {
        if (world == null || world != MinecraftClient.getInstance().world
                || BotSessions.isBackground() && !BotViewRenderer.owns((WorldRenderer) (Object) this)) ci.cancel();
    }

    @Inject(method = {"reload()V", "reload(Lnet/minecraft/resource/ResourceManager;)V"}, at = @At("TAIL"))
    private void recoin$reloadPreviews(CallbackInfo ci) {
        if (!BotViewRenderer.owns((WorldRenderer) (Object) this)) BotViewRenderer.invalidate();
    }

    @Inject(method = "renderParticles", at = @At("HEAD"), cancellable = true)
    private void recoin$skipMainParticles(CallbackInfo ci) {
        if (BotViewRenderer.isRendering()) ci.cancel();
    }
}
