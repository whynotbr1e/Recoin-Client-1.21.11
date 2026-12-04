package ru.recoin.mixins;

import com.mojang.blaze3d.systems.RenderPass;
import net.minecraft.client.gl.GlCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.render.RectBatchGate;

@Mixin(GlCommandEncoder.class)
public class GlCommandEncoderRectBatchMixin {
    @Inject(method = "createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalInt;Lcom/mojang/blaze3d/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/blaze3d/systems/RenderPass;", at = @At("HEAD"))
    private void recoin$flushRectsBeforePass(CallbackInfoReturnable<RenderPass> cir) {
        RectBatchGate.flush();
    }

    @Inject(method = "copyTextureToTexture", at = @At("HEAD"))
    private void recoin$flushRectsBeforeCopy(CallbackInfo ci) {
        RectBatchGate.flush();
    }
}
