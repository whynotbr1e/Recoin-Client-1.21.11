package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.Arrays;
import java.util.function.IntToDoubleFunction;

final class NursultanHud implements QuickImports {
    static final float HEADER = 10.5F;
    static final float LIST_HEADER = 7.5F;
    static final float CHIP_HEIGHT = 7.75F;
    static final float ROW_HEIGHT = 5.25F;
    static final float ROW_STEP = 5.75F;
    static final float ROW_OFFSET = LIST_HEADER + 0.5F;
    static final float ROW_ICON = 3.75F;
    static final int TEXT = 0xFFE8EAF2;
    static final int ACCENT = 0xFFAE8AF0;
    private static final int PANEL_COLOR = 0xA0191919;

    private NursultanHud() {
    }

    static boolean active() {
        Hud hud = Hud.getInstance();
        return hud != null && hud.hudStyleSetting.isSelected("Nursultan HUD");
    }

    static void panel(MatrixStack matrix, float x, float y, float width, float height, float radius) {
        if (width <= 0.0F || height <= 0.0F) return;
        float resolvedRadius = Hud.getInstance().resolveHudRadius(radius, width, height);
        blur.renderClassicHudBackdrop(ShapeProperties.create(matrix, x, y, width, height)
                .round(resolvedRadius).color(HudStyle.background(PANEL_COLOR)).build());
    }

    static int themeAccent() {
        return ColorUtil.overCol(HudStyle.accentStart(), HudStyle.accentEnd(), 0.5F);
    }

    static void header(DrawContext context, MatrixStack matrix, float x, float y, float width, String icon, String title) {
        panel(matrix, x, y, width, HEADER, 2.5F);
        headerContents(context, matrix, x, y, icon, title, HEADER);
    }

    static void rowsHeader(DrawContext context, MatrixStack matrix, float x, float y, float width, String icon,
                           String title, int rowCount, IntToDoubleFunction rowAlpha) {
        Hud hud = Hud.getInstance();
        float headerRadius = hud.resolveHudRadius(1.8F, width, LIST_HEADER);
        float rowRadius = hud.resolveHudRadius(1.6F, width, ROW_HEIGHT);
        blur.renderClassicHudRows(ShapeProperties.create(matrix, x, y, width, LIST_HEADER)
                .round(headerRadius).color(HudStyle.background(PANEL_COLOR)).build(),
                ROW_OFFSET, ROW_HEIGHT, ROW_STEP, rowRadius, rowCount, rowAlpha);
        headerContents(context, matrix, x, y, icon, title, LIST_HEADER);
    }

    private static void headerContents(DrawContext context, MatrixStack matrix, float x, float y,
                                       String icon, String title, float height) {
        float scale = height / HEADER;
        HudKit.iconCenter(context, icon, x + 6.0F * scale, y + height * 0.5F, 5.0F * scale, TEXT);
        divider(matrix, x + 11.0F * scale, y, height, 0x35FFFFFF);
        HudStyle.text(matrix, HudKit.font(height == LIST_HEADER ? 8 : 11), title,
                x + 13.0F * scale, y, height, TEXT);
    }

    static void divider(MatrixStack matrix, float x, float y, float height, int color) {
        float inset = height * 0.2F;
        HudKit.rect(matrix, x, y + inset, 0.35F, height - 2.0F * inset, 0.0F, color);
    }

    static Animation rowAnimation() {
        return new Animation() {
            @Override
            public double calculation(double elapsed) {
                double progress = Math.clamp(elapsed / ms, 0.0, 1.0);
                return progress * progress * (3.0 - 2.0 * progress);
            }
        }.setMs(200).setValue(1.0);
    }

    static final class Rows {
        private float[] alphas = new float[8];
        private float[] tops = new float[8];
        private float height;

        void update(int count, IntToDoubleFunction alpha) {
            if (alphas.length < count) {
                alphas = Arrays.copyOf(alphas, count);
                tops = Arrays.copyOf(tops, count);
            }
            height = LIST_HEADER;
            float top = ROW_OFFSET;
            for (int i = 0; i < count; i++) {
                float progress = Math.clamp((float) alpha.applyAsDouble(i), 0.0F, 1.0F);
                alphas[i] = progress;
                tops[i] = top;
                if (progress > 0.0F) height = top + ROW_HEIGHT * progress;
                top += ROW_STEP * progress;
            }
        }

        float alpha(int index) { return alphas[index]; }

        float top(int index) { return tops[index]; }

        float height() { return height; }
    }

    static float rowWidth(FontRenderer font, String name, String value, boolean icon) {
        return 1.75F + HudKit.width(font, name) + 3.5F + HudKit.width(font, value) + (icon ? 8.0F : 3.5F);
    }

    static void row(MatrixStack matrix, FontRenderer font, float x, float y, float width,
                    String name, String value, boolean icon) {
        HudStyle.text(matrix, font, name, x + 1.75F, y, ROW_HEIGHT, TEXT);
        float right = x + width - (icon ? 8.0F : 3.5F);
        HudStyle.text(matrix, font, value, right - HudKit.width(font, value), y, ROW_HEIGHT, TEXT);
    }

    static void chip(DrawContext context, MatrixStack matrix, float x, float y, float width, String icon,
                     String label, int color) {
        panel(matrix, x, y, width, CHIP_HEIGHT, 1.65F);
        boolean gemOnly = icon.equals(HudKit.GEM) && label.isEmpty();
        float iconX = x + (gemOnly ? width * 0.5F : 4.5F);
        HudKit.iconCenter(context, icon, iconX, y + CHIP_HEIGHT * 0.5F, gemOnly ? 3.0F : 3.75F,
                icon.equals(HudKit.LOGO) ? color : ACCENT);
        if (label.isEmpty()) return;
        FontRenderer font = HudKit.font(8);
        HudStyle.text(matrix, font, label, x + 9.0F, y, CHIP_HEIGHT, color);
    }
}
