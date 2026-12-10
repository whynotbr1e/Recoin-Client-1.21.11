package ru.recoin.implement.features.draggables;

import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.api.system.shape.implement.Blur;
import ru.recoin.api.system.shape.implement.Arc;
import ru.recoin.api.system.shape.implement.Rectangle;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render2DUtil;

public final class HudIconRail {
    static final float PADDING = 4.0F;
    static final float RAIL_WIDTH = 16.0F;
    static final float CONTENT_OFFSET = RAIL_WIDTH + PADDING;
    static final float CONTENT_TEXT_X = CONTENT_OFFSET + PADDING;
    static final float HEADER_HEIGHT = 9.0F;
    static final float ROW_HEIGHT = 9.0F;
    static final float ROW_STEP = 11.0F;
    static final float FIRST_ROW_Y = PADDING + HEADER_HEIGHT + PADDING;

    private HudIconRail() {
    }

    static void draw(AbstractDraggable draggable, MatrixStack matrix, Blur blur, Rectangle rectangle,
                     float x, float y, float width, float height) {
        drawPanel(matrix, blur, rectangle, animatedX(draggable, x), y, RAIL_WIDTH, height);
        drawPanel(matrix, blur, rectangle, x + CONTENT_OFFSET, y, width - CONTENT_OFFSET, height);
    }

    public static void drawPanel(MatrixStack matrix, Blur blur, Rectangle rectangle,
                          float x, float y, float width, float height) {
        float radius = ru.recoin.implement.features.modules.render.Hud.getInstance()
                .resolveHudRadius(6.0F, width, height);
        blur.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(radius).softness(3.5F).thickness(0.0F).quality(50)
                .outlineColor(0x00000000).color(0xF0000000).build());
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(radius).softness(1.0F).thickness(1.0F).quality(50)
                .outlineColor(ColorUtil.getOutline(0.80F)).color(0x00000000).build());
    }

    static int headerWidth(FontRenderer font, String title) {
        return Math.max(100, (int) Math.ceil(CONTENT_TEXT_X + font.getStringWidth(title) + PADDING));
    }

    static int height(float rows) {
        return (int) Math.ceil(PADDING * 2.0F + HEADER_HEIGHT + rows * ROW_STEP
                + Math.min(1.0F, rows) * (PADDING - (ROW_STEP - ROW_HEIGHT)));
    }

    static void drawHeader(AbstractDraggable draggable, MatrixStack matrix, FontRenderer font,
                           FontRenderer iconFont, String title, String icon) {
        drawHeader(draggable, matrix, font, iconFont, title, icon, 0.0F);
    }

    static void drawHeader(AbstractDraggable draggable, MatrixStack matrix, FontRenderer font,
                           FontRenderer iconFont, String title, String icon, float textInset) {
        drawText(matrix, iconFont, icon, iconX(draggable, draggable.getX(), iconFont.getStringBounds(icon).width()),
                draggable.getY() + PADDING, HEADER_HEIGHT, ColorUtil.getClientColor());
        drawText(matrix, font, title, draggable.getX() + CONTENT_TEXT_X + textInset,
                draggable.getY() + PADDING, HEADER_HEIGHT, ColorUtil.getText());
    }

    static float textY(FontRenderer font, String text, float top, float height) {
        FontRenderer.TextBounds bounds = font.getStringBounds(text);
        return top + (height - bounds.height()) * 0.5F - bounds.y() - Render2DUtil.getTextYOffset();
    }

    static void drawText(MatrixStack matrix, FontRenderer font, String text, float x,
                         float top, float height, int color) {
        font.drawString(matrix, text, x - font.getStringBounds(text).x(), textY(font, text, top, height), color);
    }

    static float timerWidth(FontRenderer font, String duration) {
        return font.getStringBounds(duration).width() + 11.5F;
    }

    static void drawTimer(MatrixStack matrix, Rectangle rectangle, Arc arc, FontRenderer font,
                          String duration, float right, float rowTop, float progress, int color) {
        float width = timerWidth(font, duration);
        float x = right - width;
        rectangle.render(ShapeProperties.create(matrix, x, rowTop, width, ROW_HEIGHT)
                .round(3.0F).softness(0.5F).thickness(1.0F).quality(50)
                .outlineColor(ColorUtil.getOutline(0.80F)).color(ColorUtil.getOutline(0.25F)).build());
        float progressX = x + 2.0F;
        float progressY = rowTop + (ROW_HEIGHT - 5.5F) * 0.5F;
        arc.render(ShapeProperties.create(matrix, progressX, progressY, 5.5F, 5.5F)
                .start(0.0F).end(360.0F).thickness(0.6F).color(0xFF1E232B).build());
        arc.render(ShapeProperties.create(matrix, progressX, progressY, 5.5F, 5.5F)
                .start(-90.0F).end(-90.0F + 360.0F * progress).thickness(0.6F).color(0xFF9BA3B1).build());
        drawText(matrix, font, duration, x + 9.5F, rowTop, ROW_HEIGHT, color);
    }

    static float animatedX(AbstractDraggable draggable, float x) {
        float progress = Math.max(0.0F, Math.min(1.0F,
                draggable.getScaleAnimation().getOutput().floatValue()));
        return x - (1.0F - progress) * 5.0F;
    }

    static float iconX(AbstractDraggable draggable, float x, float iconWidth) {
        return animatedX(draggable, x + (RAIL_WIDTH - iconWidth) * 0.5F);
    }
}
