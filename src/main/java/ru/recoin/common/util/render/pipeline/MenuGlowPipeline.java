package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.mixins.DrawContextAccessor;

public final class MenuGlowPipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_menu_glow");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/menu_glow"))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    public void draw(DrawContext context, float centerX, float centerY, float width, float height, int color) {
        if (context == null || width <= 0.0F || height <= 0.0F) return;
        color = Render2DUtil.applyRenderAlpha(color);
        if ((color >>> 24) == 0) return;
        float x1 = centerX - width / 2.0F;
        float y1 = centerY - height / 2.0F;
        float x2 = centerX + width / 2.0F;
        float y2 = centerY + height / 2.0F;
        Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
        int left = (int) Math.floor(x1);
        int top = (int) Math.floor(y1);
        ScreenRect bounds = new ScreenRect(left, top, (int) Math.ceil(x2) - left, (int) Math.ceil(y2) - top)
                .transformEachVertex(matrix);
        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(
                new GlowElement(matrix, x1, y1, x2, y2, color, bounds));
    }

    private record GlowElement(Matrix3x2f matrix, float x1, float y1, float x2, float y2, int color, ScreenRect bounds)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer consumer) {
            consumer.vertex(matrix, x1, y1).texture(-1.0F, -1.0F).color(color);
            consumer.vertex(matrix, x1, y2).texture(-1.0F, 1.0F).color(color);
            consumer.vertex(matrix, x2, y2).texture(1.0F, 1.0F).color(color);
            consumer.vertex(matrix, x2, y1).texture(1.0F, -1.0F).color(color);
        }

        @Override
        public RenderPipeline pipeline() {
            return PIPELINE;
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
