package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.api.system.shape.implement.Blur;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.MenuDraw;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.pipeline.MenuLogoPipeline;
import ru.recoin.implement.features.draggables.HudStyle;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class MenuKit implements QuickImports {
    static final int ACCENT = 0xFF87BDFF;
    static final int WHITE = 0xFFFFFFFF;
    static final int SOFT = 0x8CFFFFFF;
    static final int MUTED = 0x40FFFFFF;
    static final int GLASS = 0x0AFFFFFF;
    static final int GLASS_HOVER = 0x14FFFFFF;
    static final int GLASS_OUTLINE = 0x03FFFFFF;
    static final int OVERLAY = 0xE0121212;
    static final int DANGER = 0xFFFF5F5F;
    static final int GOLD = 0xFFFFED87;
    static final Identifier RECOIN_SCRIPT = Identifier.of("recoin", "textures/gui/menu/recoin_script.png");
    static final Identifier LIMITS_SCRIPT = Identifier.of("recoin", "textures/gui/menu/limits_script.png");
    static final String[] DISCLAIMER = {
            "Recoin is an independent third-party software project and is not affiliated with, endorsed by, or sponsored by Mojang Studios or Microsoft",
            "Minecraft is a trademark of Mojang Studios",
            "All related trademarks and copyrights belong to their respective owners"
    };
    private static final MenuLogoPipeline LOGO = new MenuLogoPipeline();
    private static final float LINE = 1.21F;
    private static final Map<Long, FontRenderer> FONTS = new HashMap<>();

    private final float width;
    private final float height;
    private final float k;

    MenuKit(int width, int height) {
        this.width = width;
        this.height = height;
        this.k = height / 1080.0F;
    }

    float s(float px) {
        return px * k;
    }

    float x(float dx) {
        return width / 2.0F + (dx - 960.0F) * k;
    }

    float y(float dy) {
        return height / 2.0F + (dy - 540.0F) * k;
    }

    float left(float dx) {
        return dx * k;
    }

    float top(float dy) {
        return dy * k;
    }

    float right(float dx) {
        return width - (1920.0F - dx) * k;
    }

    float bottom(float dy) {
        return height - (1080.0F - dy) * k;
    }

    float line(float px) {
        return px * LINE * k;
    }

    FontRenderer medium(float px) {
        return font(px, Fonts.Type.INTER_SEMI);
    }

    FontRenderer bold(float px) {
        return font(px, Fonts.Type.INTER_SEMI);
    }

    FontRenderer icons(float px) {
        return font(px, Fonts.Type.COMBINED_ICONS);
    }

    private FontRenderer font(float px, Fonts.Type type) {
        int quarter = Math.max(8, Math.round(px * k * 8.0F));
        long key = ((long) type.ordinal() << 32) | quarter;
        return FONTS.computeIfAbsent(key, ignored -> Fonts.create(quarter / 4.0F, type.getType()));
    }

    void rect(MatrixStack matrix, float x, float y, float w, float h, float radius, int fill, int outline) {
        int color = Render2DUtil.applyRenderAlpha(fill);
        int border = Render2DUtil.applyRenderAlpha(outline);
        if ((color >>> 24) == 0 && (border >>> 24) == 0) return;
        boolean queued = Render2DUtil.isQueuedShapeActive();
        Render2DUtil.setQueuedShapeActive(false);
        try {
            rectangle.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(radius)
                    .softness(0.5F)
                    .thickness((border >>> 24) == 0 ? 0.0F : Math.max(0.5F, k))
                    .quality(50.0F)
                    .outlineColor(border)
                    .color(color)
                    .build());
        } finally {
            Render2DUtil.setQueuedShapeActive(queued);
        }
    }

    void outline(MatrixStack matrix, float x, float y, float w, float h, float radius, int color, float thickness) {
        int border = Render2DUtil.applyRenderAlpha(color);
        if ((border >>> 24) == 0) return;
        boolean queued = Render2DUtil.isQueuedShapeActive();
        Render2DUtil.setQueuedShapeActive(false);
        try {
            rectangle.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(radius)
                    .softness(0.5F)
                    .thickness(Math.max(0.5F, thickness * k))
                    .quality(50.0F)
                    .outlineColor(border)
                    .color(0x00000000)
                    .build());
        } finally {
            Render2DUtil.setQueuedShapeActive(queued);
        }
    }

    float width(FontRenderer font, String text) {
        return HudStyle.textWidth(font, text);
    }

    void text(MatrixStack matrix, FontRenderer font, String text, float x, float top, float boxHeight, int color) {
        HudStyle.text(matrix, font, text, x, top, boxHeight, color);
    }

    void textCenter(MatrixStack matrix, FontRenderer font, String text, float centerX, float top, float boxHeight, int color) {
        text(matrix, font, text, centerX - width(font, text) / 2.0F, top, boxHeight, color);
    }

    float baseline(FontRenderer font, float top, float boxHeight) {
        FontRenderer.TextBounds bounds = font.getStringBounds("H");
        return top + (boxHeight + bounds.height()) * 0.5F;
    }

    void icon(MatrixStack matrix, String glyph, float x, float y, float w, float h, float px, int color) {
        FontRenderer font = icons(px);
        FontRenderer.TextBounds bounds = font.getStringBounds(glyph);
        float drawX = x + (w - bounds.width()) * 0.5F - bounds.x();
        float drawY = y + (h - bounds.height()) * 0.5F - bounds.y() - Render2DUtil.getTextYOffset();
        font.drawString(matrix, glyph, drawX, drawY, color);
    }

    void icon(MatrixStack matrix, String glyph, float x, float y, float px, int color) {
        icon(matrix, glyph, x, y, s(px), s(px), px, color);
    }

    float scriptWidth(Identifier script) {
        return s((script == LIMITS_SCRIPT ? 127.0F : 135.0F) * 0.5F);
    }

    void script(DrawContext context, Identifier script, float x, float baseline, int color) {
        float w = scriptWidth(script);
        float h = s(41.0F * 0.5F);
        float y = baseline - s(37.34F * 0.5F);
        texture(context, script, x, y, w, h, script == LIMITS_SCRIPT ? 127 : 135, 41, color);
    }

    void texture(DrawContext context, Identifier id, float x, float y, float w, float h, int texW, int texH, int color) {
        MenuDraw.texture(context, id, x, y, w, h, Render2DUtil.applyRenderAlpha(color));
    }

    void glass(MatrixStack matrix, float x, float y, float w, float h, float radius, int fill, int outline) {
        backdrop(matrix, x, y, w, h, radius);
        rect(matrix, x, y, w, h, radius, fill, outline);
    }

    void backdrop(MatrixStack matrix, float x, float y, float w, float h, float radius) {
        boolean oldHud = Render2DUtil.isHudDecorationActive();
        boolean oldGui = Render2DUtil.isGuiDecorationActive();
        Render2DUtil.setHudDecorationActive(true);
        Render2DUtil.setGuiDecorationActive(true);
        try {
            blur.setLiveMode(true);
            blur.setShadowEnabled(false);
            blur.setColorlessMode(true);
            blur.setStyledBlurRadius(s(16.5F) * (float) mc.getWindow().getScaleFactor() * Blur.SIGMA_TO_RADIUS);
            blur.render(ShapeProperties.create(matrix, x, y, w, h).round(radius).softness(0.5F)
                    .thickness(0.0F).quality(50.0F).outlineColor(0)
                    .color(Render2DUtil.applyRenderAlpha(0xFFFFFFFF)).build());
        } finally {
            blur.resetStyledBlurRadius();
            blur.setColorlessMode(false);
            blur.setShadowEnabled(true);
            blur.setLiveMode(false);
            Render2DUtil.setHudDecorationActive(oldHud);
            Render2DUtil.setGuiDecorationActive(oldGui);
        }
    }

    void heading(DrawContext context, String prefix, Identifier script, float top) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = bold(25.0F);
        float boxHeight = s(30.0F);
        float prefixWidth = font.getStringWidth(prefix);
        float total = prefixWidth + scriptWidth(script);
        float startX = x(960.0F) - total / 2.0F;
        text(matrix, font, prefix, startX, top, boxHeight, WHITE);
        script(context, script, startX + prefixWidth, baseline(font, top, boxHeight), ACCENT);
    }

    String fitText(FontRenderer font, String text, float maxWidth) {
        if (width(font, text) <= maxWidth) return text;
        int end = text.length();
        while (end > 0 && width(font, text.substring(0, end) + "...") > maxWidth) end--;
        return text.substring(0, end) + "...";
    }

    void logo(DrawContext context, float dx, float dy) {
        LOGO.draw(context, x(dx), y(dy), s(75.0F), s(38.0F), Render2DUtil.applyRenderAlpha(ACCENT));
    }

    void face(DrawContext context, String name, float x, float y, float size, float radius) {
        Identifier skin = DefaultSkinHelper.getSkinTextures(offlineUuid(name)).body().texturePath();
        Render2DUtil.drawRoundedTexture(context, skin, x, y, size, radius, 8, 8, 8, 8, 64, 64, WHITE);
        Render2DUtil.drawRoundedTexture(context, skin, x, y, size, radius, 40, 8, 8, 8, 64, 64, WHITE);
    }

    void disclaimer(MatrixStack matrix, float dx, float dy) {
        FontRenderer font = medium(10.0F);
        for (int index = 0; index < DISCLAIMER.length; index++) {
            text(matrix, font, DISCLAIMER[index], left(dx), bottom(dy + index * 12.1F), line(10.0F), MUTED);
        }
    }

    static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    static boolean inside(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    static int mix(int from, int to, float value) {
        value = Math.max(0.0F, Math.min(1.0F, value));
        int a = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * value);
        int r = Math.round(((from >>> 16) & 255) + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * value);
        int g = Math.round(((from >>> 8) & 255) + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * value);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * value);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
