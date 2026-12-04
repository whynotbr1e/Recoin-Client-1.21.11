package ru.recoin.mixins;

import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.ItemGuiAlpha;

@Mixin(GuiRenderState.class)
public class GuiRenderStateMixin {
    @Inject(method = "addItem", at = @At("HEAD"))
    private void recoin$captureItemAlpha(ItemGuiElementRenderState state, CallbackInfo ci) {
        ItemGuiAlpha.capture(state);
    }

    @Inject(method = {"addItem", "addText", "addSpecialElement", "addSimpleElement", "addSimpleElementToCurrentLayer", "addPreparedTextElement", "applyBlur"}, at = @At("HEAD"))
    private void recoin$markDirty(CallbackInfo ci) {
        GuiRenderFlusher.markStateDirty((GuiRenderState) (Object) this);
    }

    @Inject(method = "clear", at = @At("RETURN"))
    private void recoin$markClean(CallbackInfo ci) {
        GuiRenderFlusher.markStateClean((GuiRenderState) (Object) this);
    }
}
