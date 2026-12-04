package ru.recoin.mixins;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.render.ItemGuiAlpha;

@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
    @Unique
    private ItemGuiElementRenderState recoin$currentItem;

    @Inject(method = "prepareItem", at = @At("HEAD"))
    private void recoin$beginItemAlpha(ItemGuiElementRenderState state, float u, float v,
                                       int pixelsPerItem, int itemAtlasSideLength, CallbackInfo ci) {
        recoin$currentItem = state;
    }

    @ModifyArg(
            method = "prepareItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/render/state/TexturedQuadGuiElementRenderState;<init>(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/texture/TextureSetup;Lorg/joml/Matrix3x2f;IIIIFFFFILnet/minecraft/client/gui/ScreenRect;Lnet/minecraft/client/gui/ScreenRect;)V"
            ),
            index = 11
    )
    private int recoin$applyItemAlpha(int color) {

        int channel = Math.round(255.0F * ItemGuiAlpha.get(recoin$currentItem));
        return channel << 24 | channel << 16 | channel << 8 | channel;
    }

    @Inject(method = "prepareItem", at = @At("RETURN"))
    private void recoin$endItemAlpha(ItemGuiElementRenderState state, float u, float v,
                                     int pixelsPerItem, int itemAtlasSideLength, CallbackInfo ci) {
        recoin$currentItem = null;
    }

}
