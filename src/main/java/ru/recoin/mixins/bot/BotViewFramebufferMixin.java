package ru.recoin.mixins.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.bot.BotViewRenderer;

@Mixin(MinecraftClient.class)
public class BotViewFramebufferMixin {
    @Inject(method = "getFramebuffer", at = @At("HEAD"), cancellable = true)
    private void recoin$previewTarget(CallbackInfoReturnable<Framebuffer> cir) {
        Framebuffer target = BotViewRenderer.target();
        if (target != null) cir.setReturnValue(target);
    }
}
