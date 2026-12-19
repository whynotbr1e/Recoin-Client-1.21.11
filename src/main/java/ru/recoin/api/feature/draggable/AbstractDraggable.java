package ru.recoin.api.feature.draggable;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.common.QuickImports;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.events.container.SetScreenEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.features.modules.render.Hud;

@Setter
@Getter
public abstract class AbstractDraggable implements Draggable, QuickImports, QuickLogger {
    private String name;
    private int x, y, width, height;
    private int preferredX, preferredY;
    private final int defaultX, defaultY;
    private final float compactScale;
    private float elementScale = 1.0F;
    private boolean dragging, canDrag;
    private float dragVisualX, dragVisualY;

    public AbstractDraggable(String name, int x, int y, int width, int height, boolean canDrag) {
        this(name, x, y, width, height, canDrag, 1.0F);
    }

    protected AbstractDraggable(String name, int x, int y, int width, int height, boolean canDrag, float compactScale) {
        this.name = name;
        this.x = x;
        this.y = y;
        this.defaultX = x;
        this.defaultY = y;
        this.preferredX = x;
        this.preferredY = y;
        this.width = width;
        this.height = height;
        this.canDrag = canDrag;
        this.compactScale = compactScale;
    }

    public final Animation scaleAnimation = new DecelerateAnimation().setValue(1).setMs(450);

    @Override
    public boolean visible() {
        return true;
    }

    @Override
    public void tick() {}

    @Override
    public void packet(PacketEvent e) {}

    public void attack(AttackEvent e) {}

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Hud hud = Hud.getInstance();
        float scale = getRenderedScale();
        int windowWidth = window.getScaledWidth();
        int windowHeight = window.getScaledHeight();
        int radius = 3;

        float extraWidth = width * (scale - 1.0F) / 2.0F;
        float extraHeight = height * (scale - 1.0F) / 2.0F;
        float visualLeft = mouseX + dragVisualX;
        float visualTop = mouseY + dragVisualY;
        float mouseDragX = visualLeft + extraWidth;
        float mouseDragY = visualTop + extraHeight;
        if (canDragX()) {
            this.x = clampPosition(mouseDragX, width, scale, windowWidth);
        }
        if (canDragY()) {
            this.y = clampPosition(mouseDragY, height, scale, windowHeight);
        }

        for (AbstractDraggable drag : Main.getInstance().getDraggableRepository().draggable()) {
            if (!drag.canDraw(hud, drag)) continue;
            if (!drag.canDrag) continue;
            if (drag == this) continue;

            int x1 = drag.x + drag.width + radius;
            int x2 = drag.x - width - radius;

            int y1 = drag.y + drag.height + radius;
            int y2 = drag.y - height - radius;
            int y3 = drag.y;

            if (canDragX() && Math.abs(x1 - mouseDragX) <= radius) {
                drawRect(context, x1 - 0.5F,0,0.5F,windowHeight);
                this.x = x1;
            }

            if (canDragX() && Math.abs(x2 - mouseDragX) <= radius) {
                drawRect(context, x2 + width + 0.5F,0,0.5F,windowHeight);
                this.x = x2;
            }

            if (canDragY() && Math.abs(y1 - mouseDragY) <= radius) {
                drawRect(context, 0,y1 - 0.5F,windowWidth,0.5F);
                this.y = y1;
            }

            if (canDragY() && Math.abs(y2 - mouseDragY) <= radius) {
                drawRect(context, 0,y2 + height + 0.5F,windowWidth,0.5F);
                this.y = y2;
            }

            if (canDragY() && Math.abs(y3 - mouseDragY) <= radius) {
                drawRect(context, 0,y3 - 0.5F,windowWidth,0.5F);
                this.y = y3;
            }
        }

        if (canDragX() && Math.abs(x + (width - windowWidth) / 2) <= radius) {
            drawRect(context, (float) windowWidth / 2 - 0.25F,0,0.5F,windowHeight);
            this.x = (windowWidth - width) / 2;
        }

        if (canDragY() && Math.abs(y + (height - windowHeight) / 2) <= radius) {
            drawRect(context, 0, (float) windowHeight / 2 - 0.25F,windowWidth,0.5F);
            this.y = (windowHeight - height) / 2;
        }

        preferredX = x;
        preferredY = y;
    }

    @Override
    public void setScreen(SetScreenEvent e) {
        if (PlayerIntersectionUtil.isChat(e.getScreen())) {
            dragging = false;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return dragClick(mouseX, mouseY, button);
    }

    protected final boolean dragClick(double mouseX, double mouseY, int button) {
        if (isHovered(mouseX, mouseY) && button == 0 && (canDragX() || canDragY())) {
            dragging = true;
            float scale = getRenderedScale();
            float extraWidth = width * (scale - 1.0F) / 2.0F;
            float extraHeight = height * (scale - 1.0F) / 2.0F;
            dragVisualX = x - extraWidth - (float) mouseX;
            dragVisualY = y - extraHeight - (float) mouseY;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return true;
    }

    public abstract void drawDraggable(DrawContext context);

    public boolean canDragX() {
        return canDrag;
    }

    public boolean canDragY() {
        return canDrag;
    }

    public void drawRect(float x, float y, float width, float height) {
        Render2DUtil.drawQuad(x,y,width,height,ColorUtil.getText(0.5F));
    }

    public void drawRect(DrawContext context, float x, float y, float width, float height) {
        int left = Math.round(x);
        int top = Math.round(y);
        int right = left + Math.max(1, Math.round(width));
        int bottom = top + Math.max(1, Math.round(height));
        context.fill(left, top, right, bottom, 0xCCFFFFFF);
    }

    public void stopAnimation() {
        scaleAnimation.setDirection(Direction.BACKWARDS);
    }

    public void startAnimation() {
        scaleAnimation.setDirection(Direction.FORWARDS);
    }

    public void validPosition() {
        x = preferredX;
        y = preferredY;
        if (!window.isAvailable()) {
            return;
        }
        float scale = getRenderedScale();
        x = clampPosition(x, width, scale, window.getScaledWidth());
        y = clampPosition(y, height, scale, window.getScaledHeight());
    }

    private static int clampPosition(float position, int size, float scale, int viewport) {
        if (size * scale >= viewport) return Math.round((viewport - size) * 0.5F);
        float extra = size * (scale - 1.0F) * 0.5F;
        return Math.round(Math.clamp(position, extra, viewport - size - extra));
    }

    public void setWidth(int width) {
        if (width > this.width) ru.recoin.common.util.render.ChatWidgetBatch.onGrowth(this);
        this.width = width;
    }

    public void setHeight(int height) {
        if (height > this.height) ru.recoin.common.util.render.ChatWidgetBatch.onGrowth(this);
        this.height = height;
    }

    public void setX(int x) {
        if (x != this.x) ru.recoin.common.util.render.ChatWidgetBatch.onGrowth(this);
        this.x = x;
        this.preferredX = x;
    }

    public void setY(int y) {
        if (y != this.y) ru.recoin.common.util.render.ChatWidgetBatch.onGrowth(this);
        this.y = y;
        this.preferredY = y;
    }

    public int getPreferredX() {
        return preferredX;
    }

    public int getPreferredY() {
        return preferredY;
    }

    public void rescalePosition(int oldWidth, int oldHeight, int newWidth, int newHeight) {
        if (oldWidth <= 0 || oldHeight <= 0 || newWidth <= 0 || newHeight <= 0) {
            validPosition();
            return;
        }

        x = Math.round(x * (newWidth / (float) oldWidth));
        y = Math.round(y * (newHeight / (float) oldHeight));
        validPosition();
    }

    public boolean isHovered(double mouseX, double mouseY) {
        float scale = getRenderedScale();
        double extraWidth = width * (scale - 1.0F) / 2.0F;
        double extraHeight = height * (scale - 1.0F) / 2.0F;
        double left = x - extraWidth;
        double top = y - extraHeight;
        return mouseX >= left && mouseX <= left + width * scale
                && mouseY >= top && mouseY <= top + height * scale;
    }

    public boolean isCloseAnimationFinished() {
        return scaleAnimation.isFinished(Direction.BACKWARDS);
    }

    private float animatedElementScale = 1.0F;
    private long lastScaleAnimTime = 0L;

    public float getRenderedScale() {
        long time = System.currentTimeMillis();
        if (lastScaleAnimTime == 0L) {
            lastScaleAnimTime = time;
            animatedElementScale = elementScale;
        } else {
            long dt = Math.min(50L, time - lastScaleAnimTime);
            lastScaleAnimTime = time;
            if (dt != 0 && animatedElementScale != elementScale) {
                float factor = (float) (1.0D - Math.exp(-0.018D * dt));
                animatedElementScale += (elementScale - animatedElementScale) * factor;
            }
        }
        Hud hud = Hud.getInstance();
        return hud.getRenderedHudScale() * animatedElementScale;
    }

    public void setElementScale(float scale) {
        elementScale = Math.max(0.5F, Math.min(2.0F, Math.round(scale * 20.0F) / 20.0F));
        validPosition();
    }

    public void resetLayout() {
        elementScale = 1.0F;
        setX(defaultX);
        setY(defaultY);
        validPosition();
    }

    public boolean isDragging() {
        return dragging;
    }

    public boolean canDraw(Hud hud, AbstractDraggable draggable) {
        return hud.isState() && hud.interfaceSettings.isSelected(draggable.getName()) && draggable.visible();
    }
}
