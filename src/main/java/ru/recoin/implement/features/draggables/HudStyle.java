package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.GuiRenderFlusher;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.common.util.render.pipeline.DropShadowPipeline;

public final class HudStyle implements QuickImports {
    public static final int TEXT = 0xFFF5F7FF;
    public static final int MUTED = 0x80D1D9F2;
    public static final int RAISED = 0x14FFFFFF;
    public static final int BORDER = 0x0FFFFFFF;
    public static final int DANGER = 0xFFFF6B80;
    public static final int SURFACE = 0xB80D0E12;
    public static final int DARK = 0xFF0D0E12;
    public static final int SURFACE_FILL = 0x550D0E12;

    public static final float RADIUS = 4.5F;
    public static final float PAD_X = 5.0F;
    public static final float PAD_Y = 3.5F;
    public static final float LIST_PAD_Y = 4.0F;
    public static final float LINE = 8.5F;
    public static final float ROW_GAP = 3.5F;
    public static final float ITEM_GAP = 6.0F;
    public static final float ICON = 7.0F;
    public static final float ICON_GAP = 3.0F;
    public static final float DIVIDER_GAP = 7.0F;
    public static final float PILL_HEIGHT = PAD_Y * 2.0F + LINE + 1.0F;
    public static final float STACK_GAP = 4.0F;

    private HudStyle() {
    }

    public static int accent() {
        return ColorUtil.getClientColor();
    }

    public static int accentStart() {
        return ru.recoin.implement.features.modules.render.Hud.getInstance().themeGradientStart();
    }

    public static int accentEnd() {
        return ru.recoin.implement.features.modules.render.Hud.getInstance().themeGradientEnd();
    }

    public static int accent(float alpha) {
        return ColorUtil.multAlpha(accent(), alpha);
    }

    public static FontRenderer label() {
        return Fonts.getSize(13, Fonts.Type.INTER_SEMI);
    }

    public static FontRenderer title() {
        return Fonts.getSize(13, Fonts.Type.INTER_SEMI);
    }

    public static FontRenderer small(int size) {
        return Fonts.getSize(size, Fonts.Type.INTER_SEMI);
    }

    public static FontRenderer icons() {
        return Fonts.getSize(15, Fonts.Type.COMBINED_ICONS);
    }

    public static FontRenderer icons(int size) {
        return Fonts.getSize(size, Fonts.Type.COMBINED_ICONS);
    }

    public static void panel(MatrixStack matrix, float x, float y, float width, float height) {
        panel(matrix, x, y, width, height, RADIUS);
    }

    public static void panel(MatrixStack matrix, float x, float y, float width, float height, float radius) {
        blur.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(radius).softness(5).thickness(0.0F).quality(50)
                .outlineColor(0x00000000).color(SURFACE).build());
        rect(matrix, x, y, width, height, radius, background(SURFACE_FILL));
        int tintFrom = background(accent(0.11F));
        int tintTo = background(accent(0.025F));
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(radius).color(tintTo, tintFrom, tintTo, tintFrom).build());
        Matrix4f transform = matrix.peek().getPositionMatrix();
        transform.transformPosition(x, y, 0.0F, GLOW_POS);
        float scale = Math.abs(transform.m00());
        PANEL_CLIP[0] = GLOW_POS.x;
        PANEL_CLIP[1] = GLOW_POS.y;
        PANEL_CLIP[2] = width * scale;
        PANEL_CLIP[3] = height * scale;
    }

    public static int background(int color) {
        return ColorUtil.multAlpha(color,
                ru.recoin.implement.features.modules.render.Hud.getInstance().hudOpacitySetting.getValue());
    }

    public static void rect(MatrixStack matrix, float x, float y, float width, float height, float radius, int color) {
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height).round(radius).color(color).build());
    }

    public static void outlined(MatrixStack matrix, float x, float y, float width, float height, float radius,
                                int fill, int outline, float thickness) {
        if ((fill >>> 24) != 0) rect(matrix, x, y, width, height, radius, fill);
        if ((outline >>> 24) == 0 || thickness <= 0.0F) return;
        ShapeProperties stroke = ShapeProperties.create(matrix, x, y, width, height).color(outline).build();
        if (ShapeShaderRenderer.renderRingPath(stroke, radius, thickness, 0.0F, 1.0F)) return;
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(radius).softness(0.5F).thickness(thickness).quality(50)
                .outlineColor(outline).color(outline).build());
    }

    public static void glow(MatrixStack matrix, float x, float y, float width, float height, float sigma, int color) {
        glow(matrix, x, y, width, height, sigma, color, 1.0F, 1.0F);
    }

    public static void glow(MatrixStack matrix, float x, float y, float width, float height, float sigma, int color,
                            float alphaLeft, float alphaRight) {
        if (width <= 0.0F || height <= 0.0F || Render2DUtil.getRenderAlpha() <= 0.0F) return;
        float scale = prepareGlow(matrix, x, y);
        DropShadowPipeline.INSTANCE.drawGlow(GLOW_POS.x, GLOW_POS.y, width * scale, height * scale, sigma * scale,
                Render2DUtil.applyRenderAlpha(color), alphaLeft, alphaRight, PANEL_CLIP);
    }

    public static void roundGlow(MatrixStack matrix, float x, float y, float width, float height, float radius,
                                 float sigma, int color) {
        if (width <= 0.0F || height <= 0.0F || Render2DUtil.getRenderAlpha() <= 0.0F) return;
        float scale = prepareGlow(matrix, x, y);
        DropShadowPipeline.INSTANCE.drawRoundGlow(GLOW_POS.x, GLOW_POS.y, width * scale, height * scale, radius * scale, sigma * scale,
                Render2DUtil.applyRenderAlpha(color), PANEL_CLIP);
    }

    public static void shadow(MatrixStack matrix, float x, float y, float width, float height, float radius,
                              float sigma, int color) {
        if (width <= 0.0F || height <= 0.0F || Render2DUtil.getRenderAlpha() <= 0.0F) return;
        float scale = prepareGlow(matrix, x, y);
        DropShadowPipeline.INSTANCE.drawRoundGlow(GLOW_POS.x, GLOW_POS.y, width * scale, height * scale, radius * scale, sigma * scale,
                Render2DUtil.applyRenderAlpha(color), null);
    }

    private static float prepareGlow(MatrixStack matrix, float x, float y) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context != null) {
            Render2DUtil.onRender(context);
            context.drawDeferredElements();
            FontRenderer.flushQueuedText(context);
        }
        GuiRenderFlusher.flush();
        Matrix4f transform = matrix.peek().getPositionMatrix();
        transform.transformPosition(x, y, 0.0F, GLOW_POS);
        return Math.abs(transform.m00());
    }

    public static void gradientBar(MatrixStack matrix, float x, float y, float width, float height, float radius,
                                   int from, int to) {
        if (width <= 0.0F) return;
        rectangle.render(ShapeProperties.create(matrix, x, y, width, height)
                .round(radius).color(from, from, to, to).build());
    }

    public static void glowBar(MatrixStack matrix, float x, float y, float width, float height, float radius,
                               int from, int to) {
        if (width <= 0.0F) return;
        float alphaLeft = ColorUtil.alpha(from) / (float) Math.max(1, ColorUtil.alpha(to));
        glow(matrix, x, y, width, height, GLOW_SIGMA, ColorUtil.multAlpha(to, 0.6F), alphaLeft, 1.0F);
        gradientBar(matrix, x, y, width, height, radius, from, to);
    }

    public static void timerLine(MatrixStack matrix, float x, float y, float width, float height,
                                 float progress, int color) {
        float clamped = clamp01(progress);
        if (clamped <= 0.0F) return;
        float inset = RADIUS * 0.6F;
        float lineWidth = (width - inset * 2.0F) * clamped;
        float lineY = y + height - 1.0F;
        glow(matrix, x + inset, lineY, lineWidth, 1.0F, GLOW_SIGMA, ColorUtil.multAlpha(color, 0.8F), 0.15F, 1.0F);
        int from = ColorUtil.multAlpha(color, 0.15F);
        rectangle.render(ShapeProperties.create(matrix, x + inset, lineY, lineWidth, 1.0F)
                .round(0.5F).color(from, from, color, color).build());
    }

    public static void dot(MatrixStack matrix, float x, float centerY) {
        rect(matrix, x, centerY - 0.75F, 1.5F, 1.5F, 0.75F, MUTED);
    }

    public static void statusDot(MatrixStack matrix, float x, float centerY, float size, int color) {
        roundGlow(matrix, x, centerY - size / 2.0F, size, size, size / 2.0F, 1.25F, ColorUtil.multAlpha(color, 0.6F));
        rect(matrix, x, centerY - size / 2.0F, size, size, size / 2.0F, color);
    }

    public static void toggle(MatrixStack matrix, float x, float centerY, float progress) {
        float p = clamp01(progress);
        float y = centerY - 3.5F;
        if (p > 0.0F) roundGlow(matrix, x, y, 13.0F, 7.0F, 3.5F, GLOW_SIGMA, accent(0.5F * p));
        rect(matrix, x, y, 13.0F, 7.0F, 3.5F, ColorUtil.overCol(RAISED, accent(), p));
        rect(matrix, x + 1.0F + 6.0F * p, y + 1.0F, 5.0F, 5.0F, 2.5F, ColorUtil.overCol(0x80D1D9F2, 0xFFFFFFFF, p));
    }

    private static final float[] PANEL_CLIP = new float[4];
    private static final Vector3f GLOW_POS = new Vector3f();
    public static final float GLOW_SIGMA = 1.5F;

    public static float textWidth(FontRenderer font, String text) {
        return font.getStringBounds(text).width();
    }

    public static float textY(FontRenderer font, String text, float top, float height) {
        return HudIconRail.textY(font, "H", top, height);
    }

    public static float text(MatrixStack matrix, FontRenderer font, String text, float x, float top, float height, int color) {
        font.drawString(matrix, text, x - font.getStringBounds(text).x(), textY(font, text, top, height), color);
        return textWidth(font, text);
    }

    public static float icon(MatrixStack matrix, String glyph, float x, float top, float height, int color) {
        return icon(matrix, icons(), glyph, x, top, height, color);
    }

    public static float icon(MatrixStack matrix, FontRenderer font, String glyph, float x, float top, float height, int color) {
        float width = font.getStringBounds(glyph).width();
        HudIconRail.drawText(matrix, font, glyph, x + (ICON - width) * 0.5F, top, height, color);
        return ICON;
    }

    public static float divider(MatrixStack matrix, float iconX, float top, float height) {
        float x = iconX + ICON + DIVIDER_GAP * 0.5F - 0.3F;
        rect(matrix, x, top + height * 0.08F, 0.6F, height * 0.84F, 0.3F, accent(0.4F));
        return ICON + DIVIDER_GAP;
    }

    public static void glyphGlow(MatrixStack matrix, FontRenderer font, String glyph, float x, float top, float height,
                                 int color, float strength) {
        for (int ring = 0; ring < GLYPH_GLOW_RINGS.length; ring++) {
            float distance = GLYPH_GLOW_RINGS[ring] * 1.4F;
            int ringColor = ColorUtil.multAlpha(color, Math.min(1.0F, GLYPH_GLOW_ALPHA[ring] * strength));
            for (int i = 0; i < GLYPH_GLOW_STEPS; i++) {
                double angle = Math.PI * 2.0D * (i + ring * 0.5D) / GLYPH_GLOW_STEPS;
                HudIconRail.drawText(matrix, font, glyph, x + (float) Math.cos(angle) * distance,
                        top + (float) Math.sin(angle) * distance, height, ringColor);
            }
        }
    }

    public static void iconGlow(MatrixStack matrix, String glyph, float x, float top, float height, int color) {
        for (int ring = 0; ring < GLYPH_GLOW_RINGS.length; ring++) {
            float distance = GLYPH_GLOW_RINGS[ring];
            int ringColor = ColorUtil.multAlpha(color, GLYPH_GLOW_ALPHA[ring]);
            for (int i = 0; i < GLYPH_GLOW_STEPS; i++) {
                double angle = Math.PI * 2.0D * (i + ring * 0.5D) / GLYPH_GLOW_STEPS;
                icon(matrix, glyph, x + (float) Math.cos(angle) * distance, top + (float) Math.sin(angle) * distance,
                        height, ringColor);
            }
        }
    }

    private static final int GLYPH_GLOW_STEPS = 16;
    private static final float[] GLYPH_GLOW_RINGS = {0.35F, 0.7F, 1.05F, 1.4F, 1.8F, 2.2F, 2.6F};
    private static final float[] GLYPH_GLOW_ALPHA = {0.017F, 0.015F, 0.0125F, 0.0095F, 0.006F, 0.004F, 0.002F};

    public static String categoryIcon(ru.recoin.api.feature.module.ModuleCategory category) {
        return switch (category) {
            case COMBAT -> GLYPH_SWORDS;
            case MOVEMENT -> GLYPH_JUMP;
            case PLAYER -> GLYPH_USER;
            case RENDER -> GLYPH_EYE;
            case MISC -> GLYPH_GRID;
            case SCRIPTS -> GLYPH_GRID;
        };
    }

    public static float placeholderWidth(String text) {
        return PAD_X * 2.0F + ICON + ICON_GAP + textWidth(label(), text);
    }

    public static float placeholder(MatrixStack matrix, float x, float y, String glyph, String text) {
        float width = placeholderWidth(text);
        panel(matrix, x, y, width, PILL_HEIGHT);
        float top = y + PAD_Y + 0.5F;
        icon(matrix, glyph, x + PAD_X, top, LINE, accent());
        text(matrix, label(), text, x + PAD_X + ICON + ICON_GAP, top, LINE, MUTED);
        return width;
    }

    public static void withAlpha(float alpha, Runnable runnable) {
        float previous = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previous * Math.max(0.0F, Math.min(1.0F, alpha)));
        try {
            runnable.run();
        } finally {
            Render2DUtil.setRenderAlpha(previous);
        }
    }

    public static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    public static final String GLYPH_LOGO = "";
    public static final String GLYPH_USER = "";
    public static final String GLYPH_FPS = "";
    public static final String GLYPH_PING = "";
    public static final String GLYPH_TPS = "";
    public static final String GLYPH_SERVER = "";
    public static final String GLYPH_POS = "";
    public static final String GLYPH_SPEED = "";
    public static final String GLYPH_TIME = "";
    public static final String GLYPH_SWORDS = "";
    public static final String GLYPH_JUMP = "";
    public static final String GLYPH_EYE = "";
    public static final String GLYPH_FOOD = "";
    public static final String GLYPH_FLASK = "";
    public static final String GLYPH_BELL = "";
    public static final String GLYPH_KEYS = "";
    public static final String GLYPH_HAT = "";
    public static final String GLYPH_SHIELD = "";
    public static final String GLYPH_SHIELD2 = "";
    public static final String GLYPH_DIAMOND = "";
    public static final String GLYPH_HEART = "";
    public static final String GLYPH_PLAYER = "";
    public static final String GLYPH_CHEVRON = "";
    public static final String GLYPH_GRID = "";
    public static final String GLYPH_PREV = "\uE104";
    public static final String GLYPH_NEXT = "\uE105";
    public static final String GLYPH_MUSIC = "\uE109";
    public static final String GLYPH_PLAY = "\uE106";
    public static final String GLYPH_PAUSE = "\uE107";
}
