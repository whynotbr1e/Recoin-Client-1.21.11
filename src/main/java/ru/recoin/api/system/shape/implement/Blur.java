package ru.recoin.api.system.shape.implement;

import ru.recoin.compat.render.GlStateManager;
import net.minecraft.client.gl.*;
import net.minecraft.client.render.BufferBuilder;
import ru.recoin.compat.render.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL13;
import ru.recoin.api.system.shape.Shape;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.common.util.render.pipeline.DirectBlurPipeline;
import ru.recoin.common.util.render.pipeline.StyledBlurPipeline;
import ru.recoin.common.util.render.pipeline.DropShadowPipeline;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.screens.menu.MenuScreen;
import ru.recoin.implement.screens.mainmenu.RecoinMainMenuScreen;

import java.util.function.IntToDoubleFunction;

public class Blur implements Shape, QuickImports {
    private static final DirectBlurPipeline DIRECT_PIPELINE = new DirectBlurPipeline();
    private static final StyledBlurPipeline STYLED_PIPELINE = new StyledBlurPipeline();
    private static final long FRAMEBUFFER_COPY_COOLDOWN_NS = 1_000_000L;
    public Framebuffer input;
    public Vector2f resolution = new Vector2f();
    private static final float GLASS_REFRACTION = 2.0F;
    private static final float GLASS_FROST = 1.0F;
    private static final float GLASS_CHROMATIC = 0.5F;
    private static final float GLASS_SPECULAR = 0.0F;
    public static final float SIGMA_TO_RADIUS = 1.4F;
    private static final float HUD_BLUR_SIGMA = 5.0F;
    private final float[] directRadii = new float[4];
    private final Vector3f p1 = new Vector3f();
    private final Vector3f p2 = new Vector3f();
    private final Vector3f p3 = new Vector3f();
    private final Vector3f p4 = new Vector3f();
    private final Bounds directBounds = new Bounds();
    private long lastFramebufferCopyNanos;
    private boolean colorlessMode;
    private boolean exactMode;
    private boolean shadowEnabled = true;
    private float styledRadius = 63.0F;

    @Override
    public void render(ShapeProperties shape) {
        if (ru.recoin.common.util.render.Render2DUtil.getRenderAlpha() <= 0.0F) return;
        ShapeShaderRenderer.captureHudShimmer(shape, Render2DUtil.getRenderAlpha());
        if (isHudContext() && !isGuiContext() && Hud.getInstance().shouldUseSimpleHudPanels()) {
            renderSolid(shape);
            return;
        }
        if (isHudContext() && !isGuiContext() && Hud.getInstance().isLiquidGlassHud()
                && !shouldDisableBlur() && renderLiquidGlass(shape)) {
            return;
        }
        renderShadow(shape);
        if (renderDirect(shape)) return;

        setup();
        if (input != null) {
            ensureInputSnapshot();
            if (ShapeShaderRenderer.renderBlur(shape, input.getColorAttachmentView())) return;
        }
        if (ShapeShaderRenderer.renderRound(shape)) return;
        if (renderSolid(shape)) return;

        Matrix4f matrix4f = shape.getMatrix().peek().getPositionMatrix();
        BufferBuilder buffer = tessellator.get().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        drawEngine.quad(matrix4f, buffer, shape.getX(), shape.getY(), shape.getWidth(), shape.getHeight(), shape.getColor().x);

        GlStateManager._activeTexture(GL13.GL_TEXTURE0);

        BufferRenderer.drawWithGlobalProgram(buffer.end());
    }

    private boolean renderSolid(ShapeProperties shape) {
        try {
            rectangle.render(shape.toBuilder().color(solidFallbackColor(shape)).build());
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private int solidFallbackColor(ShapeProperties shape) {
        if (isGuiContext() && !isHudContext() && ColorUtil.alpha(shape.getColor().x) > 0) {
            return shape.getColor().x;
        }
        if (isHudContext() && !isGuiContext()) {
            return ColorUtil.multAlpha(0x5C03050A, Hud.getInstance().hudOpacitySetting.getValue());
        }
        return 0x5C03050A;
    }

    private void renderShadow(ShapeProperties shape) {
        if (!shadowEnabled) {
            return;
        }
        boolean hud = ru.recoin.common.util.render.Render2DUtil.isHudDecorationActive();
        boolean gui = ru.recoin.common.util.render.Render2DUtil.isGuiDecorationActive();
        boolean hudOrGui = hud || gui;
        if (!hudOrGui || isSplitHudPanel(shape)) {
            return;
        }
        if (Hud.getInstance().shouldDisableShadows(hud, gui)) {
            return;
        }
        if (shape.getWidth() <= 10.0F || shape.getHeight() <= 8.0F) {
            return;
        }

        Bounds bounds = bounds(shape);
        float scale = hudShapeScale(shape);
        if (hud && !gui) {
            DropShadowPipeline.INSTANCE.drawHudShadow(bounds.x, bounds.y, bounds.width, bounds.height,
                    remapRadii(shape), scale, Hud.getInstance().hudOpacitySetting.getValue());
            return;
        }
        DropShadowPipeline.INSTANCE.draw(bounds.x, bounds.y, bounds.width, bounds.height,
                remapRadii(shape), 8.6F * scale, 0.5F * scale,
                Render2DUtil.applyRenderAlpha(ColorUtil.getColor(0, 0, 0, 0.25F)));
    }

    private int themeShadowColor() {
        int theme = ColorUtil.getClientColor();
        int red = Math.round(ColorUtil.red(theme) * 0.42F);
        int green = Math.round(ColorUtil.green(theme) * 0.42F);
        int blue = Math.round(ColorUtil.blue(theme) * 0.42F);
        return ru.recoin.common.util.render.Render2DUtil.applyRenderAlpha(ColorUtil.getColor(red, green, blue, 0.42F));
    }

    private boolean isSplitHudPanel(ShapeProperties shape) {
        boolean topHalf = shape.getRound().x > 0.0F && shape.getRound().z > 0.0F
                && shape.getRound().y <= 0.0F && shape.getRound().w <= 0.0F;
        boolean bottomHalf = shape.getRound().y > 0.0F && shape.getRound().w > 0.0F
                && shape.getRound().x <= 0.0F && shape.getRound().z <= 0.0F;
        return topHalf || bottomHalf;
    }

    private boolean renderDirect(ShapeProperties shape) {
        try {
            Bounds bounds = bounds(shape);
            if (bounds.width <= 0.0F || bounds.height <= 0.0F) return true;
            float blurRadius = Math.max(45.0F, shape.getSoftness() * 20.0F);
            if (shouldDisableBlur()) {
                renderSolid(shape);
                return true;
            }
            int tint = getBlurTint(shape.getColor().x);
            if (useStyledBlur()) {
                STYLED_PIPELINE.drawBlur(bounds.x, bounds.y, bounds.width, bounds.height,
                        styledBlurRadius(), remapRadii(shape), tint, ColorUtil.alpha(tint) / 255.0F,
                        Render2DUtil.getRenderAlpha());
            } else {
                int color = Render2DUtil.applyRenderAlpha(tint);
                if (ColorUtil.alpha(color) <= 0) return true;
                DIRECT_PIPELINE.drawBlur(bounds.x, bounds.y, bounds.width, bounds.height,
                        blurRadius, remapRadii(shape), color);
            }
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public boolean renderGlass(ShapeProperties shape) {
        try {
            Bounds bounds = bounds(shape);
            if (bounds.width <= 0.0F || bounds.height <= 0.0F) return true;
            float opacity = ru.recoin.common.util.render.Render2DUtil.getRenderAlpha();
            if (opacity <= 0.0F) return true;
            Hud hud = Hud.getInstance();
            STYLED_PIPELINE.drawLiquidGlass(bounds.x, bounds.y, bounds.width, bounds.height,
                    0.0F, remapRadii(shape), hud.hudBlurColorSetting.getColor(), 0.0F, opacity,
                    GLASS_REFRACTION, GLASS_CHROMATIC, GLASS_SPECULAR, 0.0F);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private boolean renderLiquidGlass(ShapeProperties shape) {
        try {
            Bounds bounds = bounds(shape);
            if (bounds.width <= 0.0F || bounds.height <= 0.0F) return true;
            float opacity = ru.recoin.common.util.render.Render2DUtil.getRenderAlpha();
            if (opacity <= 0.0F) return true;

            Hud hud = Hud.getInstance();
            STYLED_PIPELINE.drawLiquidGlass(bounds.x, bounds.y, bounds.width, bounds.height,
                    styledBlurRadius(), remapRadii(shape),
                    hud.hudBlurColorSetting.getColor(), 0.24F * hud.hudOpacitySetting.getValue(), opacity,
                    GLASS_REFRACTION, GLASS_CHROMATIC, GLASS_SPECULAR, GLASS_FROST);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public void beginFrame() {
        DIRECT_PIPELINE.beginFrame();
        STYLED_PIPELINE.beginFrame();
    }

    public static void closePipelines() {
        DIRECT_PIPELINE.close();
        STYLED_PIPELINE.close();
    }

    /** Composites one frosted surface from the frame snapshot, with its own fill and design-space sigma. */
    public void renderBackdrop(ShapeProperties shape, float sigma) {
        float opacity = Render2DUtil.getRenderAlpha();
        if (opacity <= 0.0F) return;
        if (shouldDisableBlur()) {
            rectangle.render(shape);
            return;
        }
        Matrix4f transform = shape.getMatrix().peek().getPositionMatrix();
        float scale = (float) Math.hypot(transform.m00(), transform.m01());
        float radiusPx = sigma * SIGMA_TO_RADIUS * scale * (float) mc.getWindow().getScaleFactor();
        Bounds bounds = bounds(shape);
        int tint = shape.getColor().x;
        float[] radii = remapRadii(shape);
        for (int i = 0; i < radii.length; i++) radii[i] *= scale;
        STYLED_PIPELINE.drawBlur(bounds.x, bounds.y, bounds.width, bounds.height, radiusPx,
                radii, tint, ColorUtil.alpha(tint) / 255.0F, opacity);
    }

    public void renderClassicHudBackdrop(ShapeProperties shape) {
        float opacity = Render2DUtil.getRenderAlpha();
        if (opacity <= 0.0F) return;
        ShapeShaderRenderer.captureHudShimmer(shape, opacity);
        if (shouldDisableBlur()) {
            rectangle.render(shape);
            return;
        }
        Bounds bounds = bounds(shape);
        float offset = Math.max(0.5F, 2.0F * Hud.getInstance().hudBlurStrengthSetting.getValue());
        int tint = shape.getColor().x;
        STYLED_PIPELINE.drawHudBlur(bounds.x, bounds.y, bounds.width, bounds.height, offset,
                remapRadii(shape), tint, ColorUtil.alpha(tint) / 255.0F, opacity);
    }

    public void renderClassicHudRows(ShapeProperties header, float rowOffset, float rowHeight, float rowStep,
                                     float rowRadius, int rowCount, IntToDoubleFunction rowAlpha) {
        float opacity = Render2DUtil.getRenderAlpha();
        if (opacity <= 0.0F) return;
        if (ShapeShaderRenderer.isCapturingHudShimmer()) {
            ShapeShaderRenderer.captureHudShimmer(header, opacity);
            float top = header.getY() + rowOffset;
            for (int i = 0; i < rowCount; i++) {
                float alpha = Math.clamp((float) rowAlpha.applyAsDouble(i), 0.0F, 1.0F);
                ShapeShaderRenderer.captureHudShimmer(header.getMatrix(), header.getX(), top,
                        header.getWidth(), rowHeight * alpha, rowRadius, opacity * alpha);
                top += rowStep * alpha;
            }
        }
        if (shouldDisableBlur()) {
            rectangle.render(header);
            try {
                float top = header.getY() + rowOffset;
                for (int i = 0; i < rowCount; i++) {
                    float alpha = Math.clamp((float) rowAlpha.applyAsDouble(i), 0.0F, 1.0F);
                    if (alpha <= 0.0F) continue;
                    Render2DUtil.setRenderAlpha(opacity * alpha);
                    rectangle.render(header.toBuilder().y(top)
                            .height(rowHeight * alpha).round(rowRadius).build());
                    top += rowStep * alpha;
                }
            } finally {
                Render2DUtil.setRenderAlpha(opacity);
            }
            return;
        }

        Bounds bounds = bounds(header);
        float scale = bounds.height / header.getHeight();
        float offset = Math.max(0.5F, 2.0F * Hud.getInstance().hudBlurStrengthSetting.getValue());
        int tint = header.getColor().x;
        STYLED_PIPELINE.drawHudBlurRows(bounds.x, bounds.y, bounds.width, bounds.height, rowOffset * scale,
                rowHeight * scale, rowStep * scale, offset, remapRadii(header), rowRadius * scale, tint,
                ColorUtil.alpha(tint) / 255.0F, opacity, rowCount, rowAlpha);
    }

    public void setLiveMode(boolean liveMode) {
        DIRECT_PIPELINE.setLiveMode(liveMode);
        STYLED_PIPELINE.setLiveMode(liveMode);
    }

    public void setColorlessMode(boolean colorlessMode) {
        this.colorlessMode = colorlessMode;
    }

    public void setExactMode(boolean exactMode) {
        this.exactMode = exactMode;
    }

    public void setShadowEnabled(boolean shadowEnabled) {
        this.shadowEnabled = shadowEnabled;
    }

    public void setStyledBlurRadius(float radius) {
        styledRadius = Math.max(1.0F, radius);
    }

    public void resetStyledBlurRadius() {
        styledRadius = 63.0F;
    }

    private boolean useStyledBlur() {
        return isHudContext() || isGuiContext();
    }

    private boolean shouldDisableBlur() {
        return Hud.getInstance().shouldDisableBlur(isHudContext(), isGuiContext());
    }

    private boolean isHudContext() {
        return ru.recoin.common.util.render.Render2DUtil.isHudDecorationActive();
    }

    private boolean isGuiContext() {
        return ru.recoin.common.util.render.Render2DUtil.isGuiDecorationActive()
                || !isHudContext() && mc.currentScreen instanceof MenuScreen;
    }

    private float styledBlurRadius() {
        if (isHudContext() && !isGuiContext()) {
            float guiScale = Math.min(2.0F, (float) mc.getWindow().getScaleFactor());
            return Math.max(1.0F, HUD_BLUR_SIGMA * SIGMA_TO_RADIUS * guiScale
                    * Hud.getInstance().hudBlurStrengthSetting.getValue());
        }
        return styledRadius;
    }

    private int getBlurTint(int color) {
        if (exactMode) return ColorUtil.getColor(250, 255, 255, 0.58F);
        if (RecoinMainMenuScreen.isRecoinMenu(mc.currentScreen)) {
            return colorlessMode ? ColorUtil.getColor(250, 255, 255, 0.58F)
                    : ColorUtil.getColor(255, 255, 255, 0.58F);
        }
        Hud hud = Hud.getInstance();
        if (isHudContext() && !isGuiContext()) {
            return ColorUtil.multAlpha(hud.hudBlurColorSetting.getColor(), 0.58F * hud.hudOpacitySetting.getValue());
        }
        if (isGuiContext()) {
            return ColorUtil.multAlpha(hud.guiBackgroundColorSetting.getColor(), 0.58F * hud.guiOpacitySetting.getValue());
        }
        if (colorlessMode) return ColorUtil.getColor(250, 255, 255, 0.58F);
        return ColorUtil.getColor(255, 255, 255, 0.58F);
    }

    private float[] remapRadii(ShapeProperties shape) {
        float scale = hudShapeScale(shape);
        directRadii[0] = shape.getRound().x * scale;
        directRadii[1] = shape.getRound().z * scale;
        directRadii[2] = shape.getRound().w * scale;
        directRadii[3] = shape.getRound().y * scale;
        return directRadii;
    }

    private float hudShapeScale(ShapeProperties shape) {
        return isGuiContext() ? 1.0F : Render2DUtil.hudShapeScale(shape.getMatrix());
    }

    private Bounds bounds(ShapeProperties shape) {
        Matrix4f matrix = shape.getMatrix().peek().getPositionMatrix();
        matrix.transformPosition(shape.getX(), shape.getY(), 0.0F, p1);
        matrix.transformPosition(shape.getX() + shape.getWidth(), shape.getY(), 0.0F, p2);
        matrix.transformPosition(shape.getX() + shape.getWidth(), shape.getY() + shape.getHeight(), 0.0F, p3);
        matrix.transformPosition(shape.getX(), shape.getY() + shape.getHeight(), 0.0F, p4);
        float minX = Math.min(Math.min(p1.x, p2.x), Math.min(p3.x, p4.x));
        float maxX = Math.max(Math.max(p1.x, p2.x), Math.max(p3.x, p4.x));
        float minY = Math.min(Math.min(p1.y, p2.y), Math.min(p3.y, p4.y));
        float maxY = Math.max(Math.max(p1.y, p2.y), Math.max(p3.y, p4.y));
        directBounds.set(minX, minY, maxX - minX, maxY - minY);
        return directBounds;
    }

    private static final class Bounds {
        private float x, y, width, height;

        private void set(float x, float y, float width, float height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    public void setup() {
        Framebuffer buffer = mc.getFramebuffer();
        if (input == null) {
            input = new SimpleFramebuffer("recoin_blur", mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight(), false);
        }
        if (input != null && (input.textureWidth != mc.getWindow().getFramebufferWidth() || input.textureHeight != mc.getWindow().getFramebufferHeight())) {
            input.resize(mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
        }
        resolution.set((float) buffer.textureWidth, (float) buffer.textureHeight);
    }

    private void ensureInputSnapshot() {
        Framebuffer buffer = ru.recoin.common.util.render.HudLayer.source(mc.getFramebuffer());
        if (input == null || buffer == null || buffer.getColorAttachmentView() == null) return;
        long now = System.nanoTime();
        if (now - lastFramebufferCopyNanos < FRAMEBUFFER_COPY_COOLDOWN_NS) return;
        buffer.drawBlit(input.getColorAttachmentView());
        lastFramebufferCopyNanos = now;
    }
}
