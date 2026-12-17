package ru.recoin.implement.features.draggables;

import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;

import java.util.Arrays;
import java.util.function.IntToDoubleFunction;

final class DimasikHud {
    private static final float LIST_HEADER = 16.5F;
    private static final float ROW_OFFSET = 18;
    static final float ROW_HEIGHT = 10;
    private static final float ROW_STEP = 10;
    static final float ROW_ICON = 7;

    private DimasikHud() {}

    static FontRenderer icons(int size) {
        return Fonts.getSize(size, Fonts.Type.DIMASIK_ICONS);
    }

    static void header(MatrixStack matrix, float x, float y, float width, float height, String glyph, String title) {
        HudKit.panel(matrix, x, y, width, height);
        HudStyle.text(matrix, icons(16), glyph, x + 5, y, LIST_HEADER, HudKit.accent());
        HudStyle.text(matrix, HudKit.font(13), title, x + 16, y, LIST_HEADER, HudKit.TEXT);
    }

    static float rowWidth(FontRenderer font, String name, String value, boolean icon) {
        return (icon ? 25 : 16) + HudKit.width(font, name) + HudKit.width(font, value);
    }

    static void row(MatrixStack matrix, FontRenderer font, float x, float y, float width,
                    String name, String value, boolean icon) {
        HudStyle.text(matrix, font, name, x + (icon ? 16 : 5), y, ROW_HEIGHT, HudKit.TEXT);
        HudStyle.text(matrix, font, value, x + width - 5 - HudKit.width(font, value), y, ROW_HEIGHT, HudKit.accent());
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

        float height() { return height + 4; }
    }

}
