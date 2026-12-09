package ru.recoin.common.util.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import ru.recoin.mixins.DrawContextAccessor;

public final class MenuDraw {
    private static final int RING_SEGMENTS = 128;
    private static final ru.recoin.common.util.render.pipeline.MenuBackgroundBlur BACKGROUND_BLUR =
            new ru.recoin.common.util.render.pipeline.MenuBackgroundBlur();

    private MenuDraw() {
    }

    public static void texture(DrawContext context, Identifier id, float x, float y, float width, float height, int color) {
        texture(context, id, x, y, width, height, 0.0F, 0.0F, 1.0F, 1.0F, color);
    }

    public static void texture(DrawContext context, Identifier id, float x, float y, float width, float height,
                               float u0, float v0, float u1, float v1, int color) {
        texture(context, id, x, y, width, height, u0, v0, u1, v1, color, false);
    }

    public static void blurredTexture(DrawContext context, Identifier id, float width, float height,
                                      float u0, float v0, float u1, float v1) {
        texture(context, id, 0, 0, width, height, u0, v0, u1, v1, 0xFFFFFFFF, true);
    }

    private static void texture(DrawContext context, Identifier id, float x, float y, float width, float height,
                                float u0, float v0, float u1, float v1, int color, boolean blurred) {
        if (context == null || width <= 0.0F || height <= 0.0F || (color >>> 24) == 0) return;
        AbstractTexture texture = MinecraftClient.getInstance().getTextureManager().getTexture(id);
        if (texture == null) return;
        var view = blurred ? BACKGROUND_BLUR.view(texture) : texture.getGlTextureView();
        Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new TextureElement(matrix, x, y, x + width, y + height,
                u0, v0, u1, v1, color, view, bounds(matrix, x, y, x + width, y + height)));
    }

    public static void ring(DrawContext context, float centerX, float centerY, float radius, float thickness,
                            float feather, float from, float to, int color) {
        if (context == null || to <= from || (color >>> 24) == 0) return;
        Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
        float outer = radius + thickness / 2.0F + feather;
        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(new RingElement(matrix, centerX, centerY, radius,
                thickness, feather, from, to, color,
                bounds(matrix, centerX - outer, centerY - outer, centerX + outer, centerY + outer)));
    }

    private static ScreenRect bounds(Matrix3x2f matrix, float x1, float y1, float x2, float y2) {
        int left = (int) Math.floor(x1);
        int top = (int) Math.floor(y1);
        return new ScreenRect(left, top, (int) Math.ceil(x2) - left, (int) Math.ceil(y2) - top).transformEachVertex(matrix);
    }

    private record TextureElement(Matrix3x2f matrix, float x1, float y1, float x2, float y2,
                                  float u0, float v0, float u1, float v1, int color,
                                  com.mojang.blaze3d.textures.GpuTextureView view, ScreenRect bounds) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer consumer) {
            consumer.vertex(matrix, x1, y1).texture(u0, v0).color(color);
            consumer.vertex(matrix, x1, y2).texture(u0, v1).color(color);
            consumer.vertex(matrix, x2, y2).texture(u1, v1).color(color);
            consumer.vertex(matrix, x2, y1).texture(u1, v0).color(color);
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI_TEXTURED;
        }

        @Override
        public TextureSetup textureSetup() {
            return GuiTextureCache.get(view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
        }

        @Override
        public ScreenRect scissorArea() {
            return null;
        }
    }

    private record RingElement(Matrix3x2f matrix, float centerX, float centerY, float radius, float thickness,
                               float feather, float from, float to, int color, ScreenRect bounds)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer consumer) {
            int clear = color & 0x00FFFFFF;
            float inner = radius - thickness / 2.0F;
            float outer = radius + thickness / 2.0F;
            boolean fullCircle = (to - from) >= 0.999F;
            double span = fullCircle ? 1.0D : (to - from);
            int segments = Math.max(2, (int) Math.round(RING_SEGMENTS * span));
            double startAngle = Math.PI * 2.0D * from - Math.PI / 2.0D;
            float firstCos = (float) Math.cos(startAngle);
            float firstSin = (float) Math.sin(startAngle);
            float prevCos = firstCos;
            float prevSin = firstSin;
            for (int i = 0; i < segments; i++) {
                float nextCos;
                float nextSin;
                if (fullCircle && i == segments - 1) {
                    nextCos = firstCos;
                    nextSin = firstSin;
                } else {
                    double nextAngle = startAngle + Math.PI * 2.0D * span * (i + 1) / segments;
                    nextCos = (float) Math.cos(nextAngle);
                    nextSin = (float) Math.sin(nextAngle);
                }
                band(consumer, prevCos, prevSin, nextCos, nextSin, inner - feather, inner, clear, color);
                band(consumer, prevCos, prevSin, nextCos, nextSin, inner, outer, color, color);
                band(consumer, prevCos, prevSin, nextCos, nextSin, outer, outer + feather, color, clear);
                prevCos = nextCos;
                prevSin = nextSin;
            }
        }

        private void band(VertexConsumer consumer, float cosA, float sinA, float cosB, float sinB,
                          float r0, float r1, int c0, int c1) {
            consumer.vertex(matrix, centerX + cosA * r0, centerY + sinA * r0).color(c0);
            consumer.vertex(matrix, centerX + cosB * r0, centerY + sinB * r0).color(c0);
            consumer.vertex(matrix, centerX + cosB * r1, centerY + sinB * r1).color(c1);
            consumer.vertex(matrix, centerX + cosA * r1, centerY + sinA * r1).color(c1);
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
            return null;
        }
    }
}
