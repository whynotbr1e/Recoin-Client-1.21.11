package ru.recoin.implement.screens.menu.components.implement.window;

import lombok.Getter;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.screens.menu.components.AbstractComponent;

public abstract class AbstractWindow extends AbstractComponent {
    private static final long OPEN_ANIMATION_MS = 240L;
    private static final long CLOSE_ANIMATION_MS = 165L;
    private static final float BOUNCE_OVERSHOOT = 0.65F;

    private boolean dragging, draggable;
    private int dragX, dragY;
    private long openAnimStart = System.currentTimeMillis();
    private long closeAnimStart;
    private boolean closing;

    public AbstractWindow draggable(boolean draggable) {
        this.draggable = draggable;
        return this;
    }

    @Override
    public AbstractWindow size(float width, float height) {
        this.width = width;
        this.height = height;
        return this;
    }

    @Override
    public AbstractWindow position(float x, float y) {
        this.x = x;
        this.y = y;
        return this;
    }

    public float getScale() {
        long elapsed = closing
                ? System.currentTimeMillis() - closeAnimStart
                : System.currentTimeMillis() - openAnimStart;
        float duration = closing ? CLOSE_ANIMATION_MS : OPEN_ANIMATION_MS;
        float t = MathHelper.clamp(elapsed / duration, 0.0F, 1.0F);
        return closing ? 1.0F - easeInBack(t) : easeOutBack(t);
    }

    private static float easeOutBack(float t) {
        float shifted = t - 1.0F;
        float coefficient = BOUNCE_OVERSHOOT + 1.0F;
        return 1.0F + coefficient * shifted * shifted * shifted
                + BOUNCE_OVERSHOOT * shifted * shifted;
    }

    private static float easeInBack(float t) {
        float coefficient = BOUNCE_OVERSHOOT + 1.0F;
        return coefficient * t * t * t - BOUNCE_OVERSHOOT * t * t;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isHovered(mouseX, mouseY) && button == 0 && draggable) {
            dragging = true;
            dragX = (int) (x - mouseX);
            dragY = (int) (y - mouseY);
            return true;
        }
        return false;
    }
    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (dragging && draggable) {
            x = mouseX + dragX;
            y = mouseY + dragY;
        }

        float scale = Math.max(0.001F, getScale());
        float centerX = x + width / 2.0F;
        float centerY = y + height / 2.0F;
        int transformedMouseX = Math.round(centerX + (mouseX - centerX) / scale);
        int transformedMouseY = Math.round(centerY + (mouseY - centerY) / scale);
        float previousAlpha = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previousAlpha * MathHelper.clamp(scale, 0.0F, 1.0F));
        try {
            MathUtil.scale(context.getMatrices(), centerX, centerY, scale,
                    () -> {
                        drawWindow(context, transformedMouseX, transformedMouseY, delta);
                        Render2DUtil.onRender(context);
                        context.drawDeferredElements();
                        ru.recoin.api.system.font.FontRenderer.flushQueuedText(context);
                        GuiRenderFlusher.flush();
                    });
        } finally {
            Render2DUtil.setRenderAlpha(previousAlpha);
        }
    }

    protected abstract void drawWindow(DrawContext context, int mouseX, int mouseY, float delta);

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return true;
    }

    @Override
    public boolean isHover(double mouseX, double mouseY) {
        return isHovered(mouseX, mouseY);
    }

    public boolean isHovered(double mouseX, double mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    public void startCloseAnimation() {
        if (!closing) {
            closing = true;
            closeAnimStart = System.currentTimeMillis();
        }
    }

    public boolean isClosing() {
        return closing;
    }

    public boolean isCloseAnimationFinished() {
        return closing && System.currentTimeMillis() - closeAnimStart >= CLOSE_ANIMATION_MS;
    }
}
