package ru.recoin.implement.screens.menu;

import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render2DUtil;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class MenuKit {
    public static final float ROW_GAP = 2;
    public static final float CONTROL_H = 22;
    public static final int FIELD = 0x0CFFFFFF;
    public static final int GREEN = 0xFF6FD68C;
    public static final int AMBER = 0xFFE8C46A;
    public static final int RED = 0xFFFF6B78;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY_RU = DateTimeFormatter.ofPattern("d MMM", java.util.Locale.forLanguageTag("ru"));
    private static final DateTimeFormatter DAY_EN = DateTimeFormatter.ofPattern("MMM d", java.util.Locale.ENGLISH);

    private MenuKit() {
    }

    public static String tr(String ru, String en) {
        return MenuDescriptionLocalizer.isRussian() ? ru : en;
    }

    public enum Kind { PRIMARY, SECONDARY, DANGER }

    public static void caption(MatrixStack matrix, String text, float x, float y) {
        MenuStyle.font(9.5F).drawString(matrix, text.toUpperCase(java.util.Locale.ROOT), x, y, ColorUtil.multAlpha(MenuStyle.MUTED, 0.85F));
    }

    public static void captionRight(MatrixStack matrix, String text, float right, float y) {
        String upper = text.toUpperCase(java.util.Locale.ROOT);
        FontRenderer font = MenuStyle.font(9.5F);
        font.drawString(matrix, upper, right - font.getStringWidth(upper), y, ColorUtil.multAlpha(MenuStyle.MUTED, 0.85F));
    }

    public static void field(MatrixStack matrix, float x, float y, float w, float h, String value, String placeholder,
                             boolean focused, boolean selectAll) {
        MenuStyle.fill(matrix, x, y, w, h, 6, FIELD);
        MenuStyle.outline(matrix, x, y, w, h, 6, 0.6F, focused ? ColorUtil.multAlpha(MenuStyle.accent(), 0.8F) : MenuStyle.border());
        FontRenderer font = MenuStyle.font(10.0F);
        boolean empty = value.isEmpty();
        String shown = empty && !focused ? placeholder : value;
        int color = empty && !focused ? ColorUtil.multAlpha(MenuStyle.MUTED, 0.75F) : MenuStyle.TEXT;
        String fitted = MenuStyle.fit(shown, w - 16, 10.0F);
        if (focused && selectAll && !empty) {
            MenuStyle.fill(matrix, x + 7, y + h / 2 - 5.5F, font.getStringWidth(fitted), 11, 2, ColorUtil.multAlpha(MenuStyle.accent(), 0.35F));
        }
        leftCentered(matrix, font, fitted, x + 8, y + h / 2, color);
        if (focused && !selectAll && System.currentTimeMillis() % 1000 < 520) {
            float caret = x + 8 + font.getStringWidth(MenuStyle.fit(value, w - 16, 10.0F)) + 0.5F;
            MenuStyle.fill(matrix, caret, y + h / 2 - 5, 0.8F, 10, 0, MenuStyle.TEXT);
        }
    }

    public static void button(MatrixStack matrix, float x, float y, float w, float h, String label, Kind kind,
                              boolean enabled, float hover) {
        int accent = MenuStyle.accent();
        int fill;
        int text;
        switch (kind) {
            case PRIMARY -> {
                fill = enabled ? ColorUtil.multAlpha(accent, 0.82F + hover * 0.18F) : 0x14FFFFFF;
                text = enabled ? 0xFFFFFFFF : MenuStyle.MUTED;
            }
            case DANGER -> {
                fill = ColorUtil.multAlpha(RED, 0.12F + hover * 0.12F);
                text = RED;
            }
            default -> {
                fill = ColorUtil.multAlpha(0xFFFFFFFF, 0.05F + hover * 0.05F);
                text = enabled ? MenuStyle.TEXT : MenuStyle.MUTED;
            }
        }
        MenuStyle.fill(matrix, x, y, w, h, 6, fill);
        if (kind == Kind.SECONDARY) MenuStyle.outline(matrix, x, y, w, h, 6, 0.6F, MenuStyle.border());
        centered(matrix, MenuStyle.medium(10.5F), label, x + w / 2, y + h / 2, text);
    }

    public static void iconButton(MatrixStack matrix, float x, float y, float size, String glyph, int color, float hover) {
        if (hover > 0.01F) MenuStyle.fill(matrix, x, y, size, size, 6, ColorUtil.multAlpha(0xFFFFFFFF, hover * 0.08F));
        icon(matrix, glyph, x + size / 2, y + size / 2, 11, ColorUtil.overCol(color, MenuStyle.TEXT, hover * 0.6F));
    }

    public static void icon(MatrixStack matrix, String glyph, float cx, float cy, float size, int color) {
        centered(matrix, Fonts.getSize(Math.round(size * 2), Fonts.Type.COMBINED_ICONS), glyph, cx, cy, color);
    }

    public static float keycap(MatrixStack matrix, String key, float x, float cy) {
        FontRenderer font = MenuStyle.medium(8.0F);
        float w = font.getStringWidth(key) + 9;
        MenuStyle.outline(matrix, x, cy - 6.5F, w, 13, 3.5F, 0.6F, MenuStyle.border());
        MenuStyle.fill(matrix, x, cy - 6.5F, w, 13, 3.5F, 0x0AFFFFFF);
        centered(matrix, font, key, x + w / 2, cy, MenuStyle.MUTED);
        return w;
    }

    public static float tag(MatrixStack matrix, String text, float x, float cy, int color) {
        FontRenderer font = MenuStyle.medium(8.0F);
        float w = font.getStringWidth(text) + 10;
        MenuStyle.fill(matrix, x, cy - 6.0F, w, 12, 3, ColorUtil.multAlpha(color, 0.14F));
        centered(matrix, font, text, x + w / 2, cy, color);
        return w;
    }

    public static void scrollbar(MatrixStack matrix, float x, float y, float h, float content, float offset) {
        if (content <= h) return;
        float thumb = Math.max(16, h * h / content);
        float max = content - h;
        float ty = y + (-offset / max) * (h - thumb);
        MenuStyle.fill(matrix, x, ty, 2, thumb, 1, ColorUtil.multAlpha(MenuStyle.MUTED, 0.45F));
    }

    public static String when(Instant instant) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        var zone = ZoneId.systemDefault();
        LocalDate day = instant.atZone(zone).toLocalDate();
        LocalDate today = LocalDate.now(zone);
        String time = TIME.format(instant.atZone(zone));
        if (day.equals(today)) return (ru ? "сегодня, " : "today, ") + time;
        if (day.equals(today.minusDays(1))) return (ru ? "вчера, " : "yesterday, ") + time;
        return (ru ? DAY_RU : DAY_EN).format(day) + ", " + time;
    }

    public static String compact(long value) {
        boolean ru = MenuDescriptionLocalizer.isRussian();
        if (value >= 1_000_000) return trim(value / 1_000_000.0) + (ru ? "М" : "M");
        if (value >= 1_000) return trim(value / 1_000.0) + (ru ? "К" : "K");
        return Long.toString(value);
    }

    private static String trim(double value) {
        return value == Math.floor(value) || value >= 100 ? Long.toString(Math.round(value))
                : String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    public static void centered(MatrixStack matrix, FontRenderer font, String text, float cx, float cy, int color) {
        FontRenderer.TextBounds bounds = font.getStringBounds(text);
        font.drawString(matrix, text, cx - bounds.x() - bounds.width() / 2,
                cy - bounds.y() - bounds.height() / 2 - Render2DUtil.getTextYOffset(), color);
    }

    public static void leftCentered(MatrixStack matrix, FontRenderer font, String text, float x, float cy, int color) {
        FontRenderer.TextBounds bounds = font.getStringBounds(text);
        FontRenderer.TextBounds cap = font.getStringBounds("Н");
        font.drawString(matrix, text, x - bounds.x(), cy - cap.y() - cap.height() / 2 - Render2DUtil.getTextYOffset(), color);
    }

    public static void rightCentered(MatrixStack matrix, FontRenderer font, String text, float right, float cy, int color) {
        leftCentered(matrix, font, text, right - font.getStringWidth(text), cy, color);
    }
}
