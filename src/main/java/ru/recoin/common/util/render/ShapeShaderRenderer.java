package ru.recoin.common.util.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.api.system.shape.ShapeBounds;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.core.Main;
import ru.recoin.mixins.DrawContextAccessor;
import net.minecraft.client.gl.RenderPipelines;

import java.util.ArrayList;
import java.util.List;

public final class ShapeShaderRenderer {
    private static Framebuffer liquidGlassSource;
    private static final ShapeBounds PROJECTED = new ShapeBounds();
    private static final Vector3f ICON_P0 = new Vector3f();
    private static final Vector3f ICON_P1 = new Vector3f();
    private static final Vector3f ICON_P2 = new Vector3f();
    private static final Vector3f ICON_P3 = new Vector3f();
    private static final Matrix4f ICON_MATRIX = new Matrix4f();

    private static final float SHIMMER_X = 0.9044F;
    private static final float SHIMMER_Y = -0.4267F;
    private static final float SHIMMER_HALF_WIDTH = 24.0F;
    private static final List<ShimmerSurface> SHIMMER_SURFACES = new ArrayList<>();
    private static boolean captureHudShimmer;

    private static final RenderPipeline ROUND_PIPELINE = roundPipeline("round_gui").build();
    private static final RenderPipeline HUD_SHIMMER_PIPELINE = roundPipeline("hud_shimmer")
            .withShaderDefine("HUD_SHIMMER").build();
    private static final RenderPipeline DARK_TAG_PIPELINE = roundPipeline("dark_tag")
            .withShaderDefine("DARK_TAG").build();

    private static RenderPipeline.Builder roundPipeline(String name) {
        return RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/" + name))
            .withVertexShader(Identifier.of("recoin", "core/recoin_round"))
            .withFragmentShader(Identifier.of("recoin", "core/recoin_round"))
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false);
    }

    private static final RenderPipeline RING_PATH_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/ring_path_gui"))
            .withVertexShader(Identifier.of("recoin", "core/recoin_ring_path"))
            .withFragmentShader(Identifier.of("recoin", "core/recoin_ring_path"))
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build();

    private static final RenderPipeline ROUND_TEXTURE_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/round_gui_texture"))
            .withVertexShader(Identifier.of("recoin", "core/recoin_round_tex"))
            .withFragmentShader(Identifier.of("recoin", "core/recoin_round_tex"))
            .withSampler("Sampler0")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build();

    private static final RenderPipeline BLUR_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/blur_gui"))
            .withVertexShader(Identifier.of("recoin", "core/recoin_blur"))
            .withFragmentShader(Identifier.of("recoin", "core/recoin_blur"))
            .withSampler("Sampler0")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build();

    private static final RenderPipeline LIQUID_GLASS_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/liquid_glass_gui"))
            .withVertexShader(Identifier.of("recoin", "core/recoin_liquid_glass"))
            .withFragmentShader(Identifier.of("recoin", "core/recoin_liquid_glass"))
            .withSampler("Sampler0")
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build();

    private ShapeShaderRenderer() {
    }

    public static boolean renderRound(ShapeProperties shape) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null) return false;
        if (!hasVisibleRoundColor(shape)) return true;

        PROJECTED.project(shape);
        float minX = PROJECTED.x(), minY = PROJECTED.y();
        float bw = PROJECTED.width(), bh = PROJECTED.height();
        if (bw <= 0.0F || bh <= 0.0F) return true;

        float shapeScale = shapeScale(shape, bw, bh);
        float maxCornerRadius = Math.min(bw, bh) / 2.0F;
        float rTR = Math.min(Math.max(0.0F, shape.getRound().x * shapeScale), maxCornerRadius);
        float rBR = Math.min(Math.max(0.0F, shape.getRound().y * shapeScale), maxCornerRadius);
        float rTL = Math.min(Math.max(0.0F, shape.getRound().z * shapeScale), maxCornerRadius);
        float rBL = Math.min(Math.max(0.0F, shape.getRound().w * shapeScale), maxCornerRadius);

        var roundState = ((DrawContextAccessor) context).recoin$getState();
        roundState.addSimpleElement(((RoundOwner) roundState).recoin$roundPool().borrow().set(
                ROUND_PIPELINE,
                minX,
                minY,
                bw,
                bh,
                rTL,
                rTR,
                rBL,
                rBR,
                shape.getThickness(),
                Render2DUtil.applyRenderAlpha(shape.getColor().x),
                Render2DUtil.applyRenderAlpha(shape.getColor().y),
                Render2DUtil.applyRenderAlpha(shape.getColor().z),
                Render2DUtil.applyRenderAlpha(shape.getColor().w),
                currentScissor()
        ));
        return true;
    }

    public static boolean renderRoundRect(net.minecraft.client.util.math.MatrixStack matrix,
                                          float x, float y, float w, float h,
                                          float rTL, float rTR, float rBL, float rBR,
                                          float thickness,
                                          int cTL, int cBL, int cTR, int cBR) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || matrix == null) return false;
        if (Render2DUtil.getRenderAlpha() <= 0.0F || w <= 0.0F || h <= 0.0F) return true;

        int tl = Render2DUtil.applyRenderAlpha(cTL);
        int bl = Render2DUtil.applyRenderAlpha(cBL);
        int tr = Render2DUtil.applyRenderAlpha(cTR);
        int br = Render2DUtil.applyRenderAlpha(cBR);
        if (ColorUtil.alpha(tl) <= 0 && ColorUtil.alpha(bl) <= 0
                && ColorUtil.alpha(tr) <= 0 && ColorUtil.alpha(br) <= 0) {
            return true;
        }

        Matrix4f m = matrix.peek().getPositionMatrix();
        if (m.m01() != 0.0F || m.m10() != 0.0F || m.m00() <= 0.0F || m.m11() <= 0.0F) {
            return false;
        }

        float sx = m.m00();
        float sy = m.m11();
        float bw = w * sx;
        float bh = h * sy;
        if (bw <= 0.0F || bh <= 0.0F) return true;

        float shapeScale = Math.max(0.01F, Math.min(sx, sy));
        float maxCornerRadius = Math.min(bw, bh) * 0.5F;
        var roundState = ((DrawContextAccessor) context).recoin$getState();
        roundState.addSimpleElement(((RoundOwner) roundState).recoin$roundPool().borrow().set(
                ROUND_PIPELINE,
                x * sx + m.m30(),
                y * sy + m.m31(),
                bw,
                bh,
                Math.min(Math.max(0.0F, rTL * shapeScale), maxCornerRadius),
                Math.min(Math.max(0.0F, rTR * shapeScale), maxCornerRadius),
                Math.min(Math.max(0.0F, rBL * shapeScale), maxCornerRadius),
                Math.min(Math.max(0.0F, rBR * shapeScale), maxCornerRadius),
                thickness,
                tl,
                bl,
                tr,
                br,
                currentScissor()
        ));
        return true;
    }

    /** A selection border is contiguous in its own GUI layer and uses one tint and scissor. */
    public static boolean renderDashedFrame(net.minecraft.client.util.math.MatrixStack matrix,
                                            float left, float top, float right, float bottom,
                                            float dash, float step, float thickness, int color) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || !Render2DUtil.isQueuedShapeActive()) return false;
        Matrix4f m = matrix.peek().getPositionMatrix();
        if (m.m00() != 1 || m.m11() != 1 || m.m01() != 0 || m.m10() != 0 || m.m30() != 0 || m.m31() != 0)
            return false;
        if (step <= 0 || thickness <= 0 || Render2DUtil.getRenderAlpha() <= 0) return true;
        var state = ((DrawContextAccessor) context).recoin$getState();
        state.addSimpleElement(new DashedFrame(left, top, right, bottom, dash, step, thickness,
                Render2DUtil.applyRenderAlpha(color), currentScissor(), paddedBounds(left, top, right - left, bottom - top)));
        return true;
    }

    public static boolean renderFlatBox(net.minecraft.client.util.math.MatrixStack matrix,
                                        float posX, float posY, float endPosX, float endPosY, float size,
                                        int clientColor, int outlineColor) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || matrix == null) return false;
        if (Render2DUtil.getRenderAlpha() <= 0.0F) return true;

        int client = Render2DUtil.applyRenderAlpha(clientColor);
        int outline = Render2DUtil.applyRenderAlpha(outlineColor);
        if (ColorUtil.alpha(client) <= 0 && ColorUtil.alpha(outline) <= 0) return true;

        Matrix4f m = matrix.peek().getPositionMatrix();
        if (m.m01() != 0.0F || m.m10() != 0.0F || m.m00() <= 0.0F || m.m11() <= 0.0F) return false;

        float sx = m.m00();
        float sy = m.m11();
        float tx = m.m30();
        float ty = m.m31();

        float minLocalX = Math.min(posX - 1.0F, endPosX - size + 0.5F);
        float maxLocalX = Math.max(endPosX + 1.5F, posX + size);
        float minLocalY = Math.min(posY - 1.0F, endPosY - size - 1.0F);
        float maxLocalY = Math.max(endPosY + 0.5F, posY + size + 1.0F);

        float minX = minLocalX * sx + tx;
        float maxX = maxLocalX * sx + tx;
        float minY = minLocalY * sy + ty;
        float maxY = maxLocalY * sy + ty;

        int left = (int) Math.floor(minX - 0.75F);
        int top = (int) Math.floor(minY - 0.75F);
        ScreenRect bounds = new ScreenRect(
                left,
                top,
                Math.max(1, (int) Math.ceil(maxX + 0.75F) - left),
                Math.max(1, (int) Math.ceil(maxY + 0.75F) - top)
        );

        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new FlatBoxGuiElement(
                posX, posY, endPosX, endPosY, size, sx, sy, tx, ty, client, outline, bounds, currentScissor()
        ));
        return true;
    }

    public static boolean renderDarkTag(ShapeProperties shape, double shimmerCycle) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null) return false;
        PROJECTED.project(shape);
        float minX = PROJECTED.x(), minY = PROJECTED.y();
        float width = PROJECTED.width(), height = PROJECTED.height();
        if (width <= 0.0F || height <= 0.0F) return true;

        float radius = shape.getRound().x * shapeScale(shape, width, height);
        int color = Render2DUtil.applyRenderAlpha(shape.getColor().x);
        return submitDarkTag(context, minX, minY, width, height, radius, color, shimmerCycle);
    }

    public static boolean renderDarkTag(net.minecraft.client.util.math.MatrixStack matrix,
                                        float x, float y, float width, float height,
                                        float radius, int argb, double shimmerCycle) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || matrix == null) return false;
        int color = Render2DUtil.applyRenderAlpha(argb);
        if (ColorUtil.alpha(color) <= 0 || width <= 0.0F || height <= 0.0F) return true;
        Matrix4f m = matrix.peek().getPositionMatrix();
        if (m.m01() == 0.0F && m.m10() == 0.0F && m.m00() > 0.0F && m.m11() > 0.0F) {
            float sx = m.m00();
            float sy = m.m11();
            float scaledRadius = radius * Math.max(0.01F, Math.min(sx, sy));
            return submitDarkTag(context, x * sx + m.m30(), y * sy + m.m31(), width * sx, height * sy,
                    scaledRadius, color, shimmerCycle);
        }
        PROJECTED.project(m, x, y, width, height);
        float minX = PROJECTED.x(), minY = PROJECTED.y();
        float bw = PROJECTED.width(), bh = PROJECTED.height();
        if (bw <= 0.0F || bh <= 0.0F) return true;
        float scale = Math.max(0.01F, Math.min(bw / Math.max(0.001F, width), bh / Math.max(0.001F, height)));
        return submitDarkTag(context, minX, minY, bw, bh, radius * scale, color, shimmerCycle);
    }

    private static boolean submitDarkTag(DrawContext context, float minX, float minY, float width, float height,
                                         float radius, int color, double shimmerCycle) {
        float phase = (float) (shimmerCycle - minX / Math.max(1, context.getScaledWindowWidth()) * 0.18);
        phase -= (float) Math.floor(phase);
        float extent = (width * SHIMMER_X - height * SHIMMER_Y) * 0.5F;
        float span = extent + SHIMMER_HALF_WIDTH;
        float progress = Math.min(1.0F, phase * (2.6F / 1.8F));
        float offset = (progress * 2.0F - 1.0F) * span;
        var roundState = ((DrawContextAccessor) context).recoin$getState();
        roundState.addSimpleElement(((RoundOwner) roundState).recoin$roundPool().borrow().set(
                DARK_TAG_PIPELINE, minX, minY, width, height, radius, radius, radius, radius,
                offset, color, color, color, color, currentScissor()));
        return true;
    }

    public static void beginHudShimmer(boolean enabled) {
        SHIMMER_SURFACES.clear();
        captureHudShimmer = enabled;
    }

    public static boolean isCapturingHudShimmer() {
        return captureHudShimmer;
    }

    public static void captureHudShimmer(net.minecraft.client.util.math.MatrixStack matrix, float x, float y,
                                         float width, float height, float radius, float opacity) {
        if (!captureHudShimmer || opacity <= 0.0F) return;
        captureHudShimmer(ShapeProperties.create(matrix, x, y, width, height).round(radius).build(), opacity);
    }

    public static void captureHudShimmer(ShapeProperties shape, float opacity) {
        if (!captureHudShimmer || opacity <= 0.0F || shape.getWidth() <= 0.0F || shape.getHeight() <= 0.0F) return;
        Bounds rect = bounds(shape);
        if (rect.width() <= 0.0F || rect.height() <= 0.0F) return;

        float scale = shapeScale(shape, rect);
        var radii = shape.getRound();
        float center = (rect.x() + rect.width() * 0.5F) * SHIMMER_X + (rect.y() + rect.height() * 0.5F) * SHIMMER_Y;
        float extent = (rect.width() * SHIMMER_X - rect.height() * SHIMMER_Y) * 0.5F;
        SHIMMER_SURFACES.add(new ShimmerSurface(rect, radii.z * scale, radii.x * scale, radii.w * scale, radii.y * scale,
                center, extent, opacity, currentScissor()));
    }

    public static void renderHudShimmer(DrawContext context, float progress, int tint) {
        if (SHIMMER_SURFACES.isEmpty()) return;

        float first = Float.POSITIVE_INFINITY;
        float last = Float.NEGATIVE_INFINITY;
        for (ShimmerSurface surface : SHIMMER_SURFACES) {
            first = Math.min(first, surface.center() - surface.extent());
            last = Math.max(last, surface.center() + surface.extent());
        }
        float beam = first - SHIMMER_HALF_WIDTH + (last - first + 2.0F * SHIMMER_HALF_WIDTH) * progress;
        context.createNewRootLayer();
        var state = ((DrawContextAccessor) context).recoin$getState();
        for (ShimmerSurface surface : SHIMMER_SURFACES) {
            float offset = beam - surface.center();
            if (Math.abs(offset) >= surface.extent() + SHIMMER_HALF_WIDTH) continue;
            int color = ColorUtil.multAlpha(tint, surface.opacity());
            Bounds r = surface.rect();
            state.addSimpleElement(((RoundOwner) state).recoin$roundPool().borrow().set(HUD_SHIMMER_PIPELINE, r.x(), r.y(), r.width(), r.height(),
                    surface.radiusTL(), surface.radiusTR(), surface.radiusBL(), surface.radiusBR(),
                    offset, color, color, color, color, surface.scissor()));
        }
    }

    public static void endHudShimmer() {
        captureHudShimmer = false;
        SHIMMER_SURFACES.clear();
    }

    public static boolean renderRingPath(ShapeProperties shape, float radius, float thickness, float from, float to) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null) return false;
        if (to <= from) return true;
        int color = Render2DUtil.applyRenderAlpha(shape.getColor().x);
        if (ColorUtil.alpha(color) <= 0) return true;

        Bounds bounds = bounds(shape);
        if (bounds.width() <= 0.0F || bounds.height() <= 0.0F) return true;
        float scale = shapeScale(shape, bounds);
        float limit = Math.min(bounds.width(), bounds.height()) * 0.5F;
        int packedRadius = Math.max(0, Math.min(4095, Math.round(Math.min(radius * scale, limit) * 64.0F)));
        int packedThickness = Math.max(0, Math.min(4095, Math.round(thickness * scale * 64.0F)));
        int start = Math.round(Math.max(0.0F, Math.min(1.0F, from)) * 65535.0F);
        int end = Math.round(Math.max(0.0F, Math.min(1.0F, to)) * 65535.0F);

        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new RingPathGuiElement(
                bounds, packedRadius * 4096 + packedThickness, start, end, color, currentScissor(),
                paddedBounds(bounds.x(), bounds.y(), bounds.width(), bounds.height())));
        return true;
    }

    public static boolean renderArc(ShapeProperties shape) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null) return false;

        Bounds bounds = bounds(shape);
        if (bounds.width() <= 0.0F || bounds.height() <= 0.0F) return true;

        float start = shape.getStart();
        float end = shape.getEnd();
        if (!Float.isFinite(start) || !Float.isFinite(end) || start == end) return true;

        float cx = bounds.x() + bounds.width() / 2.0F;
        float cy = bounds.y() + bounds.height() / 2.0F;
        float outer = Math.min(bounds.width(), bounds.height()) / 2.0F;

        // Arc bounds already include the HUD transform. Match the stroke and feather to GUI scale 2.
        float strokeScale = Render2DUtil.isHudDecorationActive()
                ? Math.min(1.0F, 2.0F / MinecraftClient.getInstance().getWindow().getScaleFactor()) : 1.0F;
        float thickness = shape.getThickness() * strokeScale;
        float band = thickness <= 0.0F ? outer : Math.min(thickness, outer);
        float inner = Math.max(0.0F, outer - band);

        float sweep = Math.max(-360.0F, Math.min(360.0F, end - start));
        int segments = Math.max(4, Math.min(360, Math.round(Math.abs(sweep) / 2.0F)));

        float alpha = Render2DUtil.getRenderAlpha();
        int colorStart = ColorUtil.multAlpha(shape.getColor().x, alpha);
        int colorEnd = ColorUtil.multAlpha(shape.getColor().y, alpha);
        if (ColorUtil.alpha(colorStart) <= 0 && ColorUtil.alpha(colorEnd) <= 0) return true;

        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new ArcGuiElement(
                cx, cy, inner, outer, start, start + sweep, segments, 0.8F * strokeScale,
                colorStart, colorEnd, bounds.screenRect(), currentScissor()));
        return true;
    }

    public static boolean renderBlur(ShapeProperties shape) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer framebuffer = client.getFramebuffer();
        return renderBlur(shape, framebuffer == null ? null : framebuffer.getColorAttachmentView());
    }

    public static boolean renderBlur(ShapeProperties shape, GpuTextureView textureView) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || textureView == null) return false;

        Bounds bounds = bounds(shape);
        if (bounds.width() <= 0.0F || bounds.height() <= 0.0F) return true;

        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new BlurGuiElement(
                bounds,
                Math.min(maxRadius(shape) * shapeScale(shape, bounds), Math.min(bounds.width(), bounds.height()) / 2.0F),
                Render2DUtil.applyRenderAlpha(shape.getColor().x),
                textureView,
                currentScissor(),
                shapeScale(shape, bounds),
                bounds.screenRect()
        ));
        return true;
    }

    public static boolean renderLiquidGlass(ShapeProperties shape) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer framebuffer = client.getFramebuffer();
        GpuTextureView source = liquidGlassSource != null
                ? liquidGlassSource.getColorAttachmentView()
                : framebuffer == null ? null : framebuffer.getColorAttachmentView();
        return renderLiquidGlass(shape, source);
    }

    public static void captureLiquidGlassSource() {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer framebuffer = HudLayer.source(client.getFramebuffer());
        if (framebuffer == null || framebuffer.getColorAttachmentView() == null) return;

        int width = client.getWindow().getFramebufferWidth();
        int height = client.getWindow().getFramebufferHeight();
        if (liquidGlassSource == null) {
            liquidGlassSource = new SimpleFramebuffer("recoin_liquid_glass_source", width, height, false);
        }
        if (liquidGlassSource.textureWidth != width || liquidGlassSource.textureHeight != height) {
            liquidGlassSource.resize(width, height);
        }
        framebuffer.drawBlit(liquidGlassSource.getColorAttachmentView());
    }

    public static boolean renderLiquidGlass(ShapeProperties shape, GpuTextureView textureView) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || textureView == null) return false;

        Bounds bounds = bounds(shape);
        if (bounds.width() <= 0.0F || bounds.height() <= 0.0F) return true;

        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new LiquidGlassGuiElement(
                bounds,
                Math.min(maxRadius(shape) * shapeScale(shape, bounds), Math.min(bounds.width(), bounds.height()) / 2.0F),
                shape.getColor().x,
                textureView,
                currentScissor(),
                bounds.screenRect()
        ));
        return true;
    }

    public static boolean renderRoundTexture(ShapeProperties shape, GpuTextureView textureView, int color) {
        return renderRoundTexture(shape, textureView, color, 0.0F, 1.0F, 1.0F, 0.0F);
    }

    public static boolean renderRoundTexture(ShapeProperties shape, GpuTextureView textureView, int color,
                                             float u1, float v1, float u2, float v2) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || textureView == null) return false;
        if (Render2DUtil.getRenderAlpha() <= 0.0F || ColorUtil.alpha(color) <= 0) return true;

        Bounds bounds = bounds(shape);
        if (bounds.width() <= 0.0F || bounds.height() <= 0.0F) return true;

        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new RoundGpuTextureGuiElement(
                bounds,
                Math.min(maxRadius(shape) * shapeScale(shape, bounds), Math.min(bounds.width(), bounds.height()) / 2.0F),
                color,
                textureView,
                u1,
                v1,
                u2,
                v2,
                currentScissor(),
                shapeScale(shape, bounds),
                bounds.screenRect()
        ));
        return true;
    }

    public static boolean renderRoundTexture(ShapeProperties shape, Identifier texture, int color) {
        return renderRoundTexture(shape, texture, color, 0.0F, 0.0F, 1.0F, 1.0F);
    }

    public static boolean renderRoundTexture(ShapeProperties shape, Identifier texture, int color,
                                             float u1, float v1, float u2, float v2) {
        return renderRoundTexture(shape, texture, color, u1, v1, u2, v2, 0.0F);
    }

    public static boolean renderRoundTexture(ShapeProperties shape, Identifier texture, int color,
                                             float u1, float v1, float u2, float v2, float blurStrength) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || texture == null) return false;
        if (Render2DUtil.getRenderAlpha() <= 0.0F || ColorUtil.alpha(color) <= 0) return true;

        Bounds bounds = bounds(shape);
        if (bounds.width() <= 0.0F || bounds.height() <= 0.0F) return true;

        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new RoundTextureGuiElement(
                bounds,
                Math.min(maxRadius(shape) * shapeScale(shape, bounds), Math.min(bounds.width(), bounds.height()) / 2.0F),
                color,
                texture,
                u1,
                v1,
                u2,
                v2,
                currentScissor(),
                shapeScale(shape, bounds),
                Math.max(0.0F, Math.min(1.0F, blurStrength)),
                bounds.screenRect()
        ));
        return true;
    }

    public static boolean renderIcon(ShapeProperties shape, Identifier texture, int color) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || texture == null) return false;
        if (Render2DUtil.getRenderAlpha() <= 0.0F || ColorUtil.alpha(color) <= 0) return true;

        float w = shape.getWidth();
        float h = shape.getHeight();
        if (w <= 0.0F || h <= 0.0F) return true;
        float pivotX = shape.getX() + w;
        float pivotY = shape.getY();

        ICON_MATRIX.set(shape.getMatrix().peek().getPositionMatrix());
        ICON_MATRIX.translate(pivotX, pivotY, 0.0F)
                .rotateZ((float) Math.toRadians(90.0))
                .translate(-pivotX, -pivotY, 0.0F);

        float qw = h;
        float qh = w;
        ICON_MATRIX.transformPosition(pivotX, pivotY + qh, 0.0F, ICON_P0);
        ICON_MATRIX.transformPosition(pivotX + qw, pivotY + qh, 0.0F, ICON_P1);
        ICON_MATRIX.transformPosition(pivotX + qw, pivotY, 0.0F, ICON_P2);
        ICON_MATRIX.transformPosition(pivotX, pivotY, 0.0F, ICON_P3);

        float minX = Math.min(Math.min(ICON_P0.x, ICON_P1.x), Math.min(ICON_P2.x, ICON_P3.x));
        float maxX = Math.max(Math.max(ICON_P0.x, ICON_P1.x), Math.max(ICON_P2.x, ICON_P3.x));
        float minY = Math.min(Math.min(ICON_P0.y, ICON_P1.y), Math.min(ICON_P2.y, ICON_P3.y));
        float maxY = Math.max(Math.max(ICON_P0.y, ICON_P1.y), Math.max(ICON_P2.y, ICON_P3.y));
        ScreenRect bounds = new ScreenRect((int) Math.floor(minX), (int) Math.floor(minY),
                Math.max(1, (int) Math.ceil(maxX - minX)), Math.max(1, (int) Math.ceil(maxY - minY)));

        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new TexturedQuadGuiElement(
                ICON_P0.x, ICON_P0.y, 0.0F, 0.0F,
                ICON_P1.x, ICON_P1.y, 0.0F, 1.0F,
                ICON_P2.x, ICON_P2.y, 1.0F, 1.0F,
                ICON_P3.x, ICON_P3.y, 1.0F, 0.0F,
                color, texture, bounds, currentScissor()));
        return true;
    }

    public static boolean renderTexturedRect(net.minecraft.client.util.math.MatrixStack matrix, Identifier texture,
                                             float x, float y, float width, float height,
                                             float u0, float v0, float u1, float v1, int color) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null || matrix == null || texture == null) return false;
        int alphaColor = Render2DUtil.applyRenderAlpha(color);
        if (ColorUtil.alpha(alphaColor) <= 0 || width <= 0.0F || height <= 0.0F) return true;

        Matrix4f m = matrix.peek().getPositionMatrix();
        if (m.m01() != 0.0F || m.m10() != 0.0F || m.m00() <= 0.0F || m.m11() <= 0.0F) {
            return false;
        }

        float sx = m.m00();
        float sy = m.m11();
        float x0 = x * sx + m.m30();
        float y0 = y * sy + m.m31();
        float x1 = x0 + width * sx;
        float y1 = y0 + height * sy;
        int left = (int) Math.floor(x0);
        int top = (int) Math.floor(y0);
        ScreenRect bounds = new ScreenRect(
                left,
                top,
                Math.max(1, (int) Math.ceil(x1) - left),
                Math.max(1, (int) Math.ceil(y1) - top)
        );
        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new TexturedQuadGuiElement(
                x0, y0, u0, v0,
                x0, y1, u0, v1,
                x1, y1, u1, v1,
                x1, y0, u1, v0,
                alphaColor, texture, bounds, currentScissor()
        ));
        return true;
    }

    private record TexturedQuadGuiElement(float x0, float y0, float u0, float v0,
                                          float x1, float y1, float u1, float v1,
                                          float x2, float y2, float u2, float v2,
                                          float x3, float y3, float u3, float v3,
                                          int color, Identifier texture, ScreenRect bounds, ScreenRect scissor)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            vertexConsumer.vertex(x0, y0, 0.0F).texture(u0, v0).color(color);
            vertexConsumer.vertex(x1, y1, 0.0F).texture(u1, v1).color(color);
            vertexConsumer.vertex(x2, y2, 0.0F).texture(u2, v2).color(color);
            vertexConsumer.vertex(x3, y3, 0.0F).texture(u3, v3).color(color);
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI_TEXTURED;
        }

        @Override
        public TextureSetup textureSetup() {
            AbstractTexture abstractTexture = MinecraftClient.getInstance().getTextureManager().getTexture(texture);
            return GuiTextureCache.get(abstractTexture.getGlTextureView(), abstractTexture.getSampler());
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }

        @Override
        public ScreenRect bounds() {
            return bounds;
        }
    }

    private static float maxRadius(ShapeProperties shape) {
        return Math.max(Math.max(shape.getRound().x, shape.getRound().y), Math.max(shape.getRound().z, shape.getRound().w));
    }

    private static float shapeScale(ShapeProperties shape, Bounds bounds) {
        return shapeScale(shape, bounds.width(), bounds.height());
    }

    private static float shapeScale(ShapeProperties shape, float width, float height) {
        float scaleX = Math.abs(shape.getWidth()) < 0.001F ? 1.0F : width / Math.abs(shape.getWidth());
        float scaleY = Math.abs(shape.getHeight()) < 0.001F ? 1.0F : height / Math.abs(shape.getHeight());
        return Math.max(0.01F, Math.min(scaleX, scaleY));
    }

    private static boolean hasVisibleRoundColor(ShapeProperties shape) {
        if (Render2DUtil.getRenderAlpha() <= 0.0F) return false;
        if (ColorUtil.alpha(shape.getColor().x) > 0
                || ColorUtil.alpha(shape.getColor().y) > 0
                || ColorUtil.alpha(shape.getColor().z) > 0
                || ColorUtil.alpha(shape.getColor().w) > 0) {
            return true;
        }
        return shape.getThickness() > 0.0F && ColorUtil.alpha(shape.getOutlineColor()) > 0;
    }

    private static ScreenRect currentScissor() {
        Main main = Main.getInstance();
        return main == null ? null : main.getScissorManager().currentScreenRect();
    }

    private static Bounds bounds(ShapeProperties shape) {
        PROJECTED.project(shape);
        return new Bounds(PROJECTED.x(), PROJECTED.y(), PROJECTED.width(), PROJECTED.height());
    }

    private record ShimmerSurface(Bounds rect, float radiusTL, float radiusTR, float radiusBL, float radiusBR,
                                  float center, float extent, float opacity, ScreenRect scissor) {
    }

    // GUI sorting asks for the same bounds repeatedly while checking layer overlap.
    private static ScreenRect paddedBounds(float x, float y, float width, float height) {
        int left = (int) Math.floor(x - 0.75F);
        int top = (int) Math.floor(y - 0.75F);
        return new ScreenRect(left, top,
                (int) Math.ceil(x + width + 0.75F) - left,
                (int) Math.ceil(y + height + 0.75F) - top);
    }

    public interface RoundOwner {
        RoundPool recoin$roundPool();
    }

    /** Slots belong to one GUI state and remain live until its queued layers have been consumed. */
    public static final class RoundPool {
        private final RoundGuiElement[] slots = new RoundGuiElement[512];
        private int used;

        private RoundGuiElement borrow() {
            if (used == slots.length) return new RoundGuiElement();
            if (slots[used] == null) slots[used] = new RoundGuiElement();
            return slots[used++];
        }

        public void reset() {
            used = 0;
        }
    }

    private static final class RoundGuiElement implements SimpleGuiElementRenderState {
        private RenderPipeline pipeline;
        private float x, y, width, height, radiusTL, radiusTR, radiusBL, radiusBR, thickness;
        private int colorTopLeft, colorBottomLeft, colorTopRight, colorBottomRight;
        private ScreenRect scissor, bounds;

        private RoundGuiElement set(RenderPipeline pipeline, float x, float y, float width, float height,
                                    float radiusTL, float radiusTR, float radiusBL, float radiusBR,
                                    float thickness, int tl, int bl, int tr, int br, ScreenRect scissor) {
            if (bounds == null || this.x != x || this.y != y || this.width != width || this.height != height) {
                bounds = paddedBounds(x, y, width, height);
            }
            this.pipeline = pipeline;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.radiusTL = radiusTL;
            this.radiusTR = radiusTR;
            this.radiusBL = radiusBL;
            this.radiusBR = radiusBR;
            this.thickness = thickness;
            colorTopLeft = tl;
            colorBottomLeft = bl;
            colorTopRight = tr;
            colorBottomRight = br;
            this.scissor = scissor;
            return this;
        }

        @Override
        public RenderPipeline pipeline() {
            return pipeline;
        }

        @Override
        public ScreenRect bounds() {
            return bounds;
        }

        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            float radiusLimit = Math.min(width, height) * 0.5F;
            int packedTopLeftTopRight;
            int packedBottomLeftBottomRight;
            if (radiusTL == radiusTR && radiusTL == radiusBL && radiusTL == radiusBR) {
                // Every tag panel uses the same radius at all four corners.
                float precision = 255.0F / Math.max(radiusLimit, 0.001F);
                int radius = Math.max(0, Math.min(255, Math.round(radiusTL * precision)));
                packedTopLeftTopRight = packedBottomLeftBottomRight = radius * 0x101;
            } else {
                packedTopLeftTopRight = packRadiiByte(radiusTL, radiusTR, radiusLimit);
                packedBottomLeftBottomRight = packRadiiByte(radiusBL, radiusBR, radiusLimit);
            }

            emit(vertexConsumer, x, y, width, height, thickness, colorTopLeft, colorBottomLeft,
                    colorTopRight, colorBottomRight, packedTopLeftTopRight, packedBottomLeftBottomRight);
        }

        private static void emit(VertexConsumer vertexConsumer, float x0, float y0, float width, float height,
                                 float thickness, int colorTopLeft, int colorBottomLeft, int colorTopRight,
                                 int colorBottomRight, int packedTopLeftTopRight, int packedBottomLeftBottomRight) {
            float x1 = x0 + width;
            float y1 = y0 + height;
            float halfW = width * 0.5F;
            float halfH = height * 0.5F;

            vertexConsumer.vertex(x0, y0, thickness).texture(-halfW, -halfH).color(colorTopLeft).light(packedTopLeftTopRight, packedBottomLeftBottomRight);
            vertexConsumer.vertex(x0, y1, thickness).texture(-halfW, halfH).color(colorBottomLeft).light(packedTopLeftTopRight, packedBottomLeftBottomRight);
            vertexConsumer.vertex(x1, y1, thickness).texture(halfW, halfH).color(colorBottomRight).light(packedTopLeftTopRight, packedBottomLeftBottomRight);
            vertexConsumer.vertex(x1, y0, thickness).texture(halfW, -halfH).color(colorTopRight).light(packedTopLeftTopRight, packedBottomLeftBottomRight);
        }

        private static int packRadiiByte(float firstRadius, float secondRadius, float radiusLimit) {
            float precision = 255.0F / Math.max(radiusLimit, 0.001F);
            int first = Math.max(0, Math.min(255, Math.round(firstRadius * precision)));
            int second = Math.max(0, Math.min(255, Math.round(secondRadius * precision)));
            return ((first & 0xFF) << 8) | (second & 0xFF);
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }
    }

    private record DashedFrame(float left, float top, float right, float bottom, float dash, float step,
                               float thickness, int color, ScreenRect scissorArea, ScreenRect bounds)
            implements SimpleGuiElementRenderState {
        @Override public RenderPipeline pipeline() { return ROUND_PIPELINE; }
        @Override public TextureSetup textureSetup() { return TextureSetup.empty(); }

        @Override public void setupVertices(VertexConsumer vertices) {
            for (float x = left; x < right; x += step) {
                float length = Math.min(dash, right - x);
                segment(vertices, x, top, length, thickness);
                segment(vertices, x, bottom - thickness, length, thickness);
            }
            for (float y = top; y < bottom; y += step) {
                float length = Math.min(dash, bottom - y);
                segment(vertices, left, y, thickness, length);
                segment(vertices, right - thickness, y, thickness, length);
            }
        }

        private void segment(VertexConsumer vertices, float x, float y, float w, float h) {
            // Match renderRound's transformed corner subtraction, including float rounding.
            float width = (x + w) - x, height = (y + h) - y;
            if (width > 0 && height > 0)
                RoundGuiElement.emit(vertices, x, y, width, height, 0, color, color, color, color, 0, 0);
        }
    }

    private record RingPathGuiElement(Bounds rect, int packedShape, int from, int to, int color, ScreenRect scissor, ScreenRect bounds)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            float x0 = rect.x();
            float y0 = rect.y();
            float x1 = rect.x() + rect.width();
            float y1 = rect.y() + rect.height();
            float halfW = rect.width() * 0.5F;
            float halfH = rect.height() * 0.5F;
            float shape = packedShape;
            vertexConsumer.vertex(x0, y0, shape).texture(-halfW, -halfH).color(color).light(from, to);
            vertexConsumer.vertex(x0, y1, shape).texture(-halfW, halfH).color(color).light(from, to);
            vertexConsumer.vertex(x1, y1, shape).texture(halfW, halfH).color(color).light(from, to);
            vertexConsumer.vertex(x1, y0, shape).texture(halfW, -halfH).color(color).light(from, to);
        }

        @Override
        public RenderPipeline pipeline() {
            return RING_PATH_PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }
    }

    private record RoundGpuTextureGuiElement(Bounds rect, float radius, int color, GpuTextureView textureView,
                                             float u1, float v1, float u2, float v2, ScreenRect scissor, float sdfScale, ScreenRect bounds)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            float x0 = rect.x();
            float y0 = rect.y();
            float x1 = rect.x() + rect.width();
            float y1 = rect.y() + rect.height();
            float unscale = 1.0F / Math.max(sdfScale, 0.01F);
            int halfWidth = Math.max(1, Math.round(rect.width() * unscale * 8.0F));
            int halfHeight = Math.max(1, Math.round(rect.height() * unscale * 8.0F));
            float sdfRadius = radius * unscale;

            vertexConsumer.vertex(x0, y0, sdfRadius).color(color).texture(u1, v1).light(halfWidth, halfHeight).normal(0.0F, 0.0F, 0.0F);
            vertexConsumer.vertex(x0, y1, sdfRadius).color(color).texture(u1, v2).light(halfWidth, halfHeight).normal(0.0F, 1.0F, 0.0F);
            vertexConsumer.vertex(x1, y1, sdfRadius).color(color).texture(u2, v2).light(halfWidth, halfHeight).normal(1.0F, 1.0F, 0.0F);
            vertexConsumer.vertex(x1, y0, sdfRadius).color(color).texture(u2, v1).light(halfWidth, halfHeight).normal(1.0F, 0.0F, 0.0F);
        }

        @Override
        public RenderPipeline pipeline() {
            return ROUND_TEXTURE_PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            return GuiTextureCache.get(textureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }
    }

    private record RoundTextureGuiElement(Bounds rect, float radius, int color, Identifier texture,
                                          float u1, float v1, float u2, float v2, ScreenRect scissor, float sdfScale,
                                          float blurStrength, ScreenRect bounds)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            float x0 = rect.x();
            float y0 = rect.y();
            float x1 = rect.x() + rect.width();
            float y1 = rect.y() + rect.height();
            float unscale = 1.0F / Math.max(sdfScale, 0.01F);
            int halfWidth = Math.max(1, Math.round(rect.width() * unscale * 8.0F));
            int halfHeight = Math.max(1, Math.round(rect.height() * unscale * 8.0F));
            float sdfRadius = radius * unscale;

            vertexConsumer.vertex(x0, y0, sdfRadius).color(color).texture(u1, v1).light(halfWidth, halfHeight).normal(0.0F, 0.0F, blurStrength);
            vertexConsumer.vertex(x0, y1, sdfRadius).color(color).texture(u1, v2).light(halfWidth, halfHeight).normal(0.0F, 1.0F, blurStrength);
            vertexConsumer.vertex(x1, y1, sdfRadius).color(color).texture(u2, v2).light(halfWidth, halfHeight).normal(1.0F, 1.0F, blurStrength);
            vertexConsumer.vertex(x1, y0, sdfRadius).color(color).texture(u2, v1).light(halfWidth, halfHeight).normal(1.0F, 0.0F, blurStrength);
        }

        @Override
        public RenderPipeline pipeline() {
            return ROUND_TEXTURE_PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            AbstractTexture abstractTexture = net.minecraft.client.MinecraftClient.getInstance().getTextureManager().getTexture(texture);
            return GuiTextureCache.get(abstractTexture.getGlTextureView(), abstractTexture.getSampler());
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }
    }

    private record BlurGuiElement(Bounds rect, float radius, int tintColor, GpuTextureView source, ScreenRect scissor, float sdfScale, ScreenRect bounds)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            MinecraftClient client = MinecraftClient.getInstance();
            float x0 = rect.x();
            float y0 = rect.y();
            float x1 = rect.x() + rect.width();
            float y1 = rect.y() + rect.height();
            float unscale = 1.0F / Math.max(sdfScale, 0.01F);
            int halfWidth = Math.max(1, Math.round(rect.width() * unscale * 8.0F));
            int halfHeight = Math.max(1, Math.round(rect.height() * unscale * 8.0F));
            float sdfRadius = radius * unscale;

            vertexConsumer.vertex(x0, y0, sdfRadius).texture(0.0F, 0.0F).color(tintColor).light(halfWidth, halfHeight);
            vertexConsumer.vertex(x0, y1, sdfRadius).texture(0.0F, 1.0F).color(tintColor).light(halfWidth, halfHeight);
            vertexConsumer.vertex(x1, y1, sdfRadius).texture(1.0F, 1.0F).color(tintColor).light(halfWidth, halfHeight);
            vertexConsumer.vertex(x1, y0, sdfRadius).texture(1.0F, 0.0F).color(tintColor).light(halfWidth, halfHeight);
        }

        @Override
        public RenderPipeline pipeline() {
            return BLUR_PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            MinecraftClient client = MinecraftClient.getInstance();
            return GuiTextureCache.get(source,
                    RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }
    }

    private record LiquidGlassGuiElement(Bounds rect, float radius, int tintColor, GpuTextureView source, ScreenRect scissor, ScreenRect bounds)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            float x0 = rect.x();
            float y0 = rect.y();
            float x1 = rect.x() + rect.width();
            float y1 = rect.y() + rect.height();
            int halfWidth = Math.max(1, Math.round(rect.width() * 8.0F));
            int halfHeight = Math.max(1, Math.round(rect.height() * 8.0F));

            vertexConsumer.vertex(x0, y0, radius).texture(0.0F, 0.0F).color(tintColor).light(halfWidth, halfHeight);
            vertexConsumer.vertex(x0, y1, radius).texture(0.0F, 1.0F).color(tintColor).light(halfWidth, halfHeight);
            vertexConsumer.vertex(x1, y1, radius).texture(1.0F, 1.0F).color(tintColor).light(halfWidth, halfHeight);
            vertexConsumer.vertex(x1, y0, radius).texture(1.0F, 0.0F).color(tintColor).light(halfWidth, halfHeight);
        }

        @Override
        public RenderPipeline pipeline() {
            return LIQUID_GLASS_PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            return GuiTextureCache.get(source, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }
    }

    private record ArcGuiElement(float cx, float cy, float innerRadius, float outerRadius,
                                 float startDeg, float endDeg, int segments, float aa,
                                 int colorStart, int colorEnd, ScreenRect bounds, ScreenRect scissor)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            float initial = (float) Math.toRadians(startDeg);
            float sin0 = (float) Math.sin(initial), cos0 = (float) Math.cos(initial);
            for (int i = 0; i < segments; i++) {
                float t0 = (float) i / segments;
                float t1 = (float) (i + 1) / segments;
                float a1 = (float) Math.toRadians(startDeg + (endDeg - startDeg) * t1);
                float sin1 = (float) Math.sin(a1), cos1 = (float) Math.cos(a1);

                int c0 = lerpColor(colorStart, colorEnd, t0);
                int c1 = lerpColor(colorStart, colorEnd, t1);

                band(vertexConsumer, sin0, cos0, sin1, cos1, innerRadius, outerRadius, c0, c1, 1.0F, 1.0F);
                band(vertexConsumer, sin0, cos0, sin1, cos1, outerRadius, outerRadius + aa, c0, c1, 1.0F, 0.0F);
                if (innerRadius > 0.0F) {
                    float in = Math.max(0.0F, innerRadius - aa);
                    band(vertexConsumer, sin0, cos0, sin1, cos1, in, innerRadius, c0, c1, 0.0F, 1.0F);
                }
                sin0 = sin1;
                cos0 = cos1;
            }
        }

        private void band(VertexConsumer vc, float sin0, float cos0, float sin1, float cos1,
                          float rIn, float rOut, int c0, int c1, float alphaIn, float alphaOut) {
            float ox0 = cx + rOut * sin0, oy0 = cy - rOut * cos0;
            float ix0 = cx + rIn * sin0, iy0 = cy - rIn * cos0;
            float ox1 = cx + rOut * sin1, oy1 = cy - rOut * cos1;
            float ix1 = cx + rIn * sin1, iy1 = cy - rIn * cos1;

            int cOut0 = scaleAlpha(c0, alphaOut), cIn0 = scaleAlpha(c0, alphaIn);
            int cOut1 = scaleAlpha(c1, alphaOut), cIn1 = scaleAlpha(c1, alphaIn);

            vc.vertex(ox0, oy0, 0.0F).color(cOut0);
            vc.vertex(ix0, iy0, 0.0F).color(cIn0);
            vc.vertex(ix1, iy1, 0.0F).color(cIn1);
            vc.vertex(ox1, oy1, 0.0F).color(cOut1);
        }

        private static int scaleAlpha(int color, float mult) {
            int alpha = Math.round(((color >>> 24) & 0xFF) * Math.max(0.0F, Math.min(1.0F, mult)));
            return (alpha << 24) | (color & 0x00FFFFFF);
        }

        private static int lerpColor(int a, int b, float t) {
            int aa = (a >>> 24) & 0xFF, ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
            int ba = (b >>> 24) & 0xFF, br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
            int oa = Math.round(aa + (ba - aa) * t);
            int or = Math.round(ar + (br - ar) * t);
            int og = Math.round(ag + (bg - ag) * t);
            int ob = Math.round(ab + (bb - ab) * t);
            return (oa << 24) | (or << 16) | (og << 8) | ob;
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }

        @Override
        public ScreenRect bounds() {
            return bounds;
        }
    }

    private record FlatBoxGuiElement(float posX, float posY, float endPosX, float endPosY, float size,
                                     float sx, float sy, float tx, float ty,
                                     int clientColor, int outlineColor,
                                     ScreenRect bounds, ScreenRect scissor)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertexConsumer) {
            if (ColorUtil.alpha(outlineColor) > 0) {
                emitQuad(vertexConsumer, posX - 1.0F, posY - 1.0F, size + 1.0F, 1.5F, outlineColor);
                emitQuad(vertexConsumer, posX - 1.0F, posY + 0.5F, 1.5F, size + 0.5F, outlineColor);
                emitQuad(vertexConsumer, posX - 1.0F, endPosY - size - 1.0F, 1.5F, size, outlineColor);
                emitQuad(vertexConsumer, posX - 1.0F, endPosY - 1.0F, size + 1.0F, 1.5F, outlineColor);
                emitQuad(vertexConsumer, endPosX - size + 0.5F, posY - 1.0F, size + 1.0F, 1.5F, outlineColor);
                emitQuad(vertexConsumer, endPosX, posY + 0.5F, 1.5F, size + 0.5F, outlineColor);
                emitQuad(vertexConsumer, endPosX, endPosY - size - 1.0F, 1.5F, size, outlineColor);
                emitQuad(vertexConsumer, endPosX - size + 0.5F, endPosY - 1.0F, size + 1.0F, 1.5F, outlineColor);
            }
            if (ColorUtil.alpha(clientColor) > 0) {
                emitQuad(vertexConsumer, posX - 0.5F, posY - 0.5F, size, 0.5F, clientColor);
                emitQuad(vertexConsumer, posX - 0.5F, posY, 0.5F, size + 0.5F, clientColor);
                emitQuad(vertexConsumer, posX - 0.5F, endPosY - size - 0.5F, 0.5F, size, clientColor);
                emitQuad(vertexConsumer, posX - 0.5F, endPosY - 0.5F, size, 0.5F, clientColor);
                emitQuad(vertexConsumer, endPosX - size + 1.0F, posY - 0.5F, size, 0.5F, clientColor);
                emitQuad(vertexConsumer, endPosX + 0.5F, posY, 0.5F, size + 0.5F, clientColor);
                emitQuad(vertexConsumer, endPosX + 0.5F, endPosY - size - 0.5F, 0.5F, size, clientColor);
                emitQuad(vertexConsumer, endPosX - size + 1.0F, endPosY - 0.5F, size, 0.5F, clientColor);
            }
        }

        private void emitQuad(VertexConsumer vc, float x, float y, float w, float h, int color) {
            float sw = w * sx;
            float sh = h * sy;
            if (sw <= 0.0F || sh <= 0.0F) return;
            float x0 = x * sx + tx;
            float y0 = y * sy + ty;
            float x1 = x0 + sw;
            float y1 = y0 + sh;

            vc.vertex(x0, y0, 0.0F).color(color);
            vc.vertex(x0, y1, 0.0F).color(color);
            vc.vertex(x1, y1, 0.0F).color(color);
            vc.vertex(x1, y0, 0.0F).color(color);
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }

        @Override
        public ScreenRect bounds() {
            return bounds;
        }
    }

    private record Bounds(float x, float y, float width, float height) {
        ScreenRect screenRect() {
            return new ScreenRect((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(width), (int) Math.ceil(height));
        }
    }
}
