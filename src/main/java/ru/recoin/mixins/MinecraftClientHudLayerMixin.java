package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.render.HudLayer;

@Mixin(MinecraftClient.class)
public class MinecraftClientHudLayerMixin {
    @Inject(method = "getFramebuffer", at = @At("HEAD"), cancellable = true)
    private void recoin$hudLayerTarget(CallbackInfoReturnable<Framebuffer> cir) {
        Framebuffer target = HudLayer.drawTarget();
        if (target != null) {
            cir.setReturnValue(target);
        }
    }
}
