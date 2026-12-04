package ru.recoin.mixins;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.core.Main;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.features.modules.render.AuctionHelper;
import ru.recoin.implement.features.modules.render.ViewModel;
import ru.recoin.implement.screens.hud.HudEditorOverlay;

import java.util.ArrayList;
import java.util.List;

@Mixin(ChatScreen.class)
public class ChatScreenMixin extends Screen implements QuickImports {
    @Shadow
    protected TextFieldWidget chatField;

    protected ChatScreenMixin() {
        super(Text.empty());
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Hud hud = Hud.getInstance();
        List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().renderOrder();
        for (int i = draggables.size() - 1; i >= 0; i--) {
            AbstractDraggable draggable = draggables.get(i);
            if (draggable.isDragging() && draggable.canDraw(hud, draggable)) {
                draggable.render(context, mouseX, mouseY, delta);
                break;
            }
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void recoin$renderAuctionCalculator(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        float previousTextYOffset = Render2DUtil.getTextYOffset();
        Render2DUtil.setTextYOffset(-2.5F);
        try {
            HudEditorOverlay.render(context, mouseX, mouseY);
            Render2DUtil.onRender(context);
            context.drawDeferredElements();
            FontRenderer.flushQueuedText(context);
        } finally {
            Render2DUtil.setQueuedShapeActive(false);
            Render2DUtil.setTextYOffset(previousTextYOffset);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setRenderAlpha(1.0F);
            Render2DUtil.setHudDecorationActive(false);
        }
        if (chatField != null) {
            AuctionHelper helper = AuctionHelper.getInstance();
            String preview = helper == null ? null : helper.getCalculatorPreview(chatField.getText());
            if (preview != null) {
                int x = chatField.getCharacterX(chatField.getText().length()) + 5;
                int y = chatField.getY();
                context.drawTextWithShadow(textRenderer, preview, x, y, 0xFF55FF55);
            }
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(Click click, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.buttonInfo().button();

        if (HudEditorOverlay.click(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
            return;
        }

        Hud hud = Hud.getInstance();
        boolean handled = false;
        List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().draggable();
        synchronized (draggables) {
            for (int i = draggables.size() - 1; i >= 0; i--) {
                AbstractDraggable draggable = draggables.get(i);
                if (draggable.canDraw(hud, draggable) && draggable.isHovered(mouseX, mouseY)) {
                    Main.getInstance().getDraggableRepository().bringToFront(draggable);
                    draggable.mouseClicked(mouseX, mouseY, button);
                    handled = true;
                    break;
                }
            }
        }
        if (handled) {
            cir.setReturnValue(true);
            return;
        }

        ViewModel viewModel = ViewModel.getInstance();
        if (viewModel != null && viewModel.isState() && viewModel.onMouseClick(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
            return;
        }

        new ArrayList<>(draggables).forEach(draggable -> draggable.mouseClicked(mouseX, mouseY, button));
    }

    @Override
    public boolean mouseReleased(Click click) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.buttonInfo().button();

        new ArrayList<>(Main.getInstance().getDraggableRepository().draggable())
                .forEach(draggable -> draggable.mouseReleased(mouseX, mouseY, button));

        return super.mouseReleased(click);
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void recoin$onMouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount, CallbackInfoReturnable<Boolean> cir) {
        ViewModel viewModel = ViewModel.getInstance();
        if (viewModel != null && viewModel.isState() && viewModel.onMouseScroll(mouseX, mouseY, verticalAmount)) {
            cir.setReturnValue(true);
            return;
        }
        if (this.client != null && this.client.inGameHud != null && this.client.inGameHud.getChatHud() != null && this.client.options != null) {
            double chatWidth = net.minecraft.client.gui.hud.ChatHud.getWidth(this.client.options.getChatWidth().getValue()) + 30.0D;
            double screenHeight = this.client.getWindow().getScaledHeight();
            if (mouseX <= chatWidth && mouseY <= screenHeight - 20.0D) {
                return;
            }
        }
    }
}
