package ru.recoin.implement.screens.menu;

import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.core.Main;

public final class MenuControls {
    private MenuControls() {}

    public static float sliderProgress(float current, float target) {
        return (float) MathUtil.interpolateSmooth(2.2D, current, Math.max(0, Math.min(1, target)));
    }

    public static void toggle(MatrixStack matrix, float x, float y, float progress) {
        toggle(matrix, x, y, 22, 14, progress);
    }

    public static void toggle(MatrixStack matrix, float x, float y, float width, float height, float progress) {
        float active = Math.max(0, Math.min(1, progress));
        float knob = height - 6.0F;
        MenuStyle.fill(matrix, x, y, width, height, height / 2, ColorUtil.overCol(0x0DFFFFFF, MenuStyle.accent(), active));
        MenuStyle.fill(matrix, x + 3 + active * (width - height), y + 3, knob, knob, knob / 2,
                ColorUtil.overCol(0xFF747474, 0xFFFFFFFF, active));
    }

    public static void slider(MatrixStack matrix, float x, float centerY, float width, float progress) {
        float value = Math.max(0, Math.min(1, progress));
        float span = Math.max(0, width - 8);
        MenuStyle.fill(matrix, x + 4, centerY - 1.5F, span, 3, 1.5F, MenuStyle.cardHover());
        MenuStyle.fill(matrix, x + 4, centerY - 1.5F, span * value, 3, 1.5F, MenuStyle.accent());
        MenuStyle.fill(matrix, x + span * value, centerY - 4, 8, 8, 4, MenuStyle.TEXT);
    }

    public static void color(MatrixStack matrix, float x, float y, int color, float bounce) {
        float size = 18 * bounce;
        float inset = (18 - size) / 2;
        MenuStyle.fill(matrix, x + inset, y + inset, size, size, 4 * bounce, color);
        MenuStyle.outline(matrix, x + inset, y + inset, size, size, 4 * bounce, 0.65F, 0x80909FB5);
    }

    public static float bindWidth(String text) {
        return MenuStyle.font(7.5F).getStringBounds(text).width()
                + Fonts.getMenuSize(12, Fonts.Type.COMBINED_ICONS).getStringBounds("\uE01D").width() + 11;
    }

    public static void bind(MatrixStack matrix, float right, float centerY, float width, String text, float active) {
        float x = right - width;
        MenuStyle.fill(matrix, x, centerY - 6.75F, width, 13.5F, 3.5F,
                ColorUtil.overCol(0x42242B38, ColorUtil.multAlpha(MenuStyle.accent(), 0.35F), active));
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), x + 2, centerY - 6.75F, Math.max(0, width - 4), 13.5F);
        try {
            FontRenderer icon = Fonts.getMenuSize(12, Fonts.Type.COMBINED_ICONS);
            float iconWidth = icon.getStringBounds("\uE01D").width();
            centered(matrix, icon, "\uE01D", x + 4 + iconWidth / 2, centerY, MenuStyle.accent());
            centered(matrix, MenuStyle.font(7.5F), text, (x + 4 + iconWidth + 3 + right - 4) / 2, centerY,
                    ColorUtil.overCol(MenuStyle.MUTED, MenuStyle.TEXT, active));
        } finally {
            scissor.pop();
        }
    }

    private static void centered(MatrixStack matrix, FontRenderer font, String text, float x, float y, int color) {
        var bounds = font.getStringBounds(text);
        font.drawString(matrix, text, x - bounds.x() - bounds.width() / 2,
                y - bounds.y() - bounds.height() / 2 - Render2DUtil.getTextYOffset(), color);
    }
}
