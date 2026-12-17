package ru.recoin.mixins;

import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.recoin.api.system.font.GuiGlyphBuffer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.ItemGuiAlpha;
import ru.recoin.common.util.render.GuiItemState;
import net.minecraft.client.render.item.KeyedItemRenderState;

@Mixin(GuiRenderState.class)
public class GuiRenderStateMixin implements GuiGlyphBuffer.SnapshotOwner, GuiItemState.Owner {
    @Unique
    private GuiItemState.Pool recoin$itemStates;

    @Override
    public KeyedItemRenderState recoin$borrowItemState() {
        if (recoin$itemStates == null) recoin$itemStates = new GuiItemState.Pool();
        return recoin$itemStates.borrow();
    }

    @Unique
    private GuiGlyphBuffer.SnapshotPool recoin$glyphSnapshots;

    @Override
    public GuiGlyphBuffer recoin$snapshotGlyphs(GuiGlyphBuffer source) {
        if (recoin$glyphSnapshots == null) recoin$glyphSnapshots = new GuiGlyphBuffer.SnapshotPool();
        return recoin$glyphSnapshots.snapshot(source);
    }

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
        if (recoin$itemStates != null) recoin$itemStates.reset();
        if (recoin$glyphSnapshots != null) recoin$glyphSnapshots.reset();
        GuiRenderFlusher.markStateClean((GuiRenderState) (Object) this);
    }
}
