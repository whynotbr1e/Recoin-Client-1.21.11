package ru.recoin.implement.screens.menu;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.TextFitCache;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.common.util.render.pipeline.DropShadowPipeline;
import ru.recoin.implement.features.modules.render.Hud;
import java.util.HashMap;
import java.util.Map;

public final class MenuStyle {
    public static final long OPEN_ANIMATION_MS = 190L;
    public static final long CLOSE_ANIMATION_MS = 165L;
    public static final float FRAME_RADIUS = 20.0F;
    public static final float FRAME_BLUR_SIGMA = 25.0F;
    public static final float SIDEBAR_WIDTH = 190.0F;
    public static final float SIDEBAR_INSET = 10.0F;
    public static final int SUBTLE_STROKE = 0x05FFFFFF;
    public static final double BUTTON_HOVER_SMOOTH = 2.2D;
    public static final double CHIP_SELECTION_SMOOTH = 1.75D;
    public static final int ACCENT = 0xFF3895FF;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int MUTED = 0xFF858585;
    public static final int BORDER = 0x0FFFFFFF;
    public static final int SURFACE = 0xE1121212;
    public static final int CONTENT = 0x12FFFFFF;
    public static final int CARD = 0x06FFFFFF;
    public static final int CARD_HOVER = 0x13FFFFFF;

    public static int accent() {
        Hud hud = Hud.getInstance();
        if (hud == null) return ACCENT;
        hud.syncThemeAccent();
        int color = hud.guiAccentColorSetting.getColor();
        return color == 0xFF6C9AFD && hud.themeSetting.isSelected("Blue") ? ACCENT : color;
    }

    public static int surface() {
        return background(SURFACE);
    }

    public static void frame(MatrixStack matrix, float x, float y, float w, float h, float radius) {
        QuickImports.blur.renderBackdrop(ShapeProperties.create(matrix, x, y, w, h)
                .round(radius).color(frameTint()).build(), FRAME_BLUR_SIGMA);
        shadow(matrix, x, y, w, h, radius);
    }

    public static int frameTint() {
        Hud hud = Hud.getInstance();
        int color = hud.guiBackgroundColorSetting.getColor();
        int rgb = color & 0xFFFFFF;
        return background((Math.round(ColorUtil.alpha(color) * 0.80F) << 24) | rgb);
    }

    public static int content() {
        return background(CONTENT);
    }

    public static int card() {
        return background(CARD);
    }

    public static int moduleBackground() {
        return background(CARD);
    }

    public static int cardHover() {
        return background(CARD_HOVER);
    }

    public static float backgroundOpacity() {
        Hud hud = Hud.getInstance();
        return hud == null ? 1.0F : Math.max(0.1F, Math.min(1.0F, hud.guiOpacitySetting.getValue()));
    }

    private static int background(int color) {
        return ColorUtil.multAlpha(color, backgroundOpacity());
    }

    public static int border() {
        return BORDER;
    }
    private static final Map<Float, FontRenderer> REGULAR_FONTS = new HashMap<>();
    private static final TextFitCache FIT_CACHE = new TextFitCache();

    private MenuStyle() {
    }

    public static FontRenderer font(float size) {
        return REGULAR_FONTS.computeIfAbsent(size, value -> Fonts.create(value * 2, Fonts.Type.INTER_SEMI.getType()));
    }

    public static FontRenderer medium(float size) {
        return font(size);
    }

    public static String fitMedium(String text, float width, float size) {
        return fit(text, width, medium(size));
    }

    public static String fit(String text, float width, float size) {
        return fit(text, width, font(size));
    }

    private static String fit(String text, float width, FontRenderer font) {
        if (font.getStringWidth(text) <= width) return text;
        String cached = FIT_CACHE.get(font, text, width);
        if (cached != null) return cached;
        String suffix = "…";
        if (font.getStringWidth(suffix) > width) return FIT_CACHE.put(font, text, width, "");
        int end = text.length();
        while (end > 0 && font.getStringWidth(text.substring(0, end) + suffix) > width) end--;
        return FIT_CACHE.put(font, text, width, text.substring(0, end) + suffix);
    }

    public static void fill(MatrixStack matrix, float x, float y, float w, float h, float radius, int color) {
        if (!ShapeShaderRenderer.renderRoundRect(matrix, x, y, w, h, radius, radius, radius, radius, 0.0F,
                color, color, color, color)) {
            ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, x, y, w, h).round(radius).color(color).build());
        }
    }

    public static void separator(MatrixStack matrix, float x, float y, float length, boolean vertical) {
        float thickness = 0.65F;
        float endX = x + (vertical ? 0 : length);
        float endY = y + (vertical ? length : 0);
        var context = Render2DUtil.getActiveContext();
        if (context != null) {
            var transform = context.getMatrices();
            if (Math.abs(transform.m01()) < 0.0001F && Math.abs(transform.m10()) < 0.0001F
                    && transform.m00() > 0.0001F && transform.m11() > 0.0001F) {
                float pixels = (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
                float scaleX = transform.m00() * pixels;
                float scaleY = transform.m11() * pixels;
                float offsetX = transform.m20() * pixels;
                float offsetY = transform.m21() * pixels;
                x = (Math.round(x * scaleX + offsetX) - offsetX) / scaleX;
                y = (Math.round(y * scaleY + offsetY) - offsetY) / scaleY;
                endX = (Math.round(endX * scaleX + offsetX) - offsetX) / scaleX;
                endY = (Math.round(endY * scaleY + offsetY) - offsetY) / scaleY;
                float scale = vertical ? scaleX : scaleY;
                thickness = Math.max(1, Math.round(thickness * scale)) / scale;
            }
        }
        fill(matrix, x, y, vertical ? thickness : endX - x,
                vertical ? endY - y : thickness, 0, border());
    }

    public static void shadow(MatrixStack matrix, float x, float y, float w, float h, float radius) {
        Hud hud = Hud.getInstance();
        if (hud != null && hud.shouldDisableShadows(false, true)) return;
        float strength = hud != null ? hud.getShadowStrength() : 0.0F;
        if (strength <= 0.001F) return;
        Matrix4f transform = matrix.peek().getPositionMatrix();
        Vector3f position = transform.transformPosition(x, y, 0, new Vector3f());
        float scale = Math.abs(transform.m00());
        float r = radius * scale;
        DropShadowPipeline.INSTANCE.draw(position.x, position.y, w * scale, h * scale,
                new float[]{r, r, r, r}, 16 * scale, 1.5F * scale,
                Render2DUtil.applyRenderAlpha(ColorUtil.multAlpha(0xB8000000, strength)));
    }

    public static void gradient(MatrixStack matrix, float x, float y, float w, float h, float radius, int top, int bottom) {
        if (!ShapeShaderRenderer.renderRoundRect(matrix, x, y, w, h, radius, radius, radius, radius, 0.0F,
                top, top, bottom, bottom)) {
            ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, x, y, w, h)
                    .round(radius).color(top, top, bottom, bottom).build());
        }
    }

    public static void gradientLeft(MatrixStack matrix, float x, float y, float w, float h,
                                    float radius, int top, int bottom) {
        if (!ShapeShaderRenderer.renderRoundRect(matrix, x, y, w, h, radius, 0.0F, radius, 0.0F, 0.0F,
                top, top, bottom, bottom)) {
            ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, x, y, w, h)
                    .round(0, 0, radius, radius).color(top, top, bottom, bottom).build());
        }
    }

    public static void gradientRight(MatrixStack matrix, float x, float y, float w, float h,
                                     float radius, int top, int bottom) {
        if (!ShapeShaderRenderer.renderRoundRect(matrix, x, y, w, h, 0.0F, radius, 0.0F, radius, 0.0F,
                top, top, bottom, bottom)) {
            ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, x, y, w, h)
                    .round(radius, radius, 0, 0).color(top, top, bottom, bottom).build());
        }
    }

    public static void bottomRight(MatrixStack matrix, float x, float y, float w, float h,
                                   float radius, int color) {
        if (!ShapeShaderRenderer.renderRoundRect(matrix, x, y, w, h, 0.0F, 0.0F, 0.0F, radius, 0.0F,
                color, color, color, color)) {
            ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, x, y, w, h)
                    .round(0, radius, 0, 0).color(color).build());
        }
    }

    public static void outline(MatrixStack matrix, float x, float y, float w, float h, float radius, int color) {
        outline(matrix, x, y, w, h, radius, 1.0F, color);
    }

    public static void outline(MatrixStack matrix, float x, float y, float w, float h, float radius, float thickness, int color) {
        Matrix4f transform = matrix.peek().getPositionMatrix();
        float scale = (transform.m01() == 0.0F && transform.m10() == 0.0F && transform.m00() > 0.0F)
                ? transform.m00()
                : (float) Math.hypot(transform.m00(), transform.m01());
        if (!ShapeShaderRenderer.renderRoundRect(matrix, x, y, w, h, radius, radius, radius, radius, thickness * scale,
                color, color, color, color)) {
            ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, x, y, w, h)
                    .round(radius).thickness(thickness * scale).color(color).build());
        }
    }

    public static void toggle(MatrixStack matrix, float x, float y, float progress) {
        MenuControls.toggle(matrix, x, y, progress);
    }

    public static final class PageFade {
        private Object page;
        private long changedAt;

        public void render(Object next, Runnable draw) {
            long now = System.nanoTime();
            if (!next.equals(page)) {
                if (page != null) changedAt = now;
                page = next;
            }
            float t = Math.min(1, (now - changedAt) / 180_000_000F);
            float previous = Render2DUtil.getRenderAlpha();
            Render2DUtil.setRenderAlpha(previous * t * t * (3 - 2 * t));
            try {
                draw.run();
            } finally {
                Render2DUtil.setRenderAlpha(previous);
            }
        }
    }

    public static <K> float toggleProgress(Map<K, Animation> animations, K key, boolean enabled) {
        Direction direction = enabled ? Direction.FORWARDS : Direction.BACKWARDS;
        Animation animation = animations.computeIfAbsent(key, ignored -> {
            Animation initial = new DecelerateAnimation().setMs(150).setValue(1);
            initial.setDirection(direction);
            return initial.complete();
        });
        animation.setDirection(direction);
        return (float) animation.getOutputValue();
    }

    public static void star(MatrixStack matrix, float x, float y, float size, int color) {
        Fonts.getSize(Math.round(size * 2.0F), Fonts.Type.COMBINED_ICONS)
                .drawString(matrix, "\uE0AB", x, y, color);
    }
}
