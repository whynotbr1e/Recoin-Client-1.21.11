package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import ru.recoin.common.util.render.GuiTextureCache;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.mixins.DrawContextAccessor;

public final class MenuLogoPipeline {
    private static final Identifier SANTA_HAT = Identifier.of("recoin", "textures/menu/santa_hat.png");
    private static final Identifier TEXTURE = Identifier.of("minecraft", "textures/gui/menu_logo_distance.png");
    private static final float TEXTURE_LOGO_WIDTH = 1024.0F;
    private static final float TEXTURE_LOGO_HEIGHT = 517.0F;
    private static final float TEXTURE_PADDING = 128.0F;
    private static final RenderPipeline PIPELINE = createPipeline(false);
    private static final RenderPipeline GLOW_PIPELINE = createPipeline(true);

    private static RenderPipeline createPipeline(boolean glow) {
        var builder = RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", glow ? "pipeline/menu_logo_glow" : "pipeline/menu_logo"))
                    .withVertexShader(Identifier.of("minecraft", "core/recoin_menu_glow"))
                    .withFragmentShader(Identifier.of("minecraft", "core/recoin_menu_logo"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withSampler("Sampler0")
                    .withBlend(glow ? new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE) : BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false);
        if (glow) builder.withShaderDefine("LOGO_GLOW");
        return RenderPipelines.register(builder.build());
    }

    public void draw(DrawContext context, float x, float y, float width, float height, int color) {
        color = Render2DUtil.applyRenderAlpha(color);
        if (context == null || width <= 0.0F || height <= 0.0F || (color >>> 24) == 0) return;
        float paddingX = width * TEXTURE_PADDING / TEXTURE_LOGO_WIDTH;
        float paddingY = height * TEXTURE_PADDING / TEXTURE_LOGO_HEIGHT;
        float x1 = x - paddingX;
        float y1 = y - paddingY;
        float x2 = x + width + paddingX;
        float y2 = y + height + paddingY;
        Matrix3x2f matrix = new Matrix3x2f(context.getMatrices());
        int left = (int) Math.floor(x1);
        int top = (int) Math.floor(y1);
        ScreenRect bounds = new ScreenRect(left, top, (int) Math.ceil(x2) - left, (int) Math.ceil(y2) - top)
                .transformEachVertex(matrix);
        var state = ((DrawContextAccessor) context).recoin$getState();
        state.addSimpleElement(new LogoElement(matrix, x1, y1, x2, y2, color, bounds, false));
        float hatWidth = width * 0.68F;
        float hatHeight = hatWidth * (2.0F / 3.0F);
        ru.recoin.common.util.render.MenuDraw.texture(context, SANTA_HAT,
                x + width * 0.52F, y - hatHeight * 0.72F, hatWidth, hatHeight,
                (color & 0xFF000000) | 0x00FFFFFF);
    }

    private record LogoElement(Matrix3x2f matrix, float x1, float y1, float x2, float y2, int color, ScreenRect bounds, boolean glow)
            implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer consumer) {
            consumer.vertex(matrix, x1, y1).texture(0.0F, 0.0F).color(color);
            consumer.vertex(matrix, x1, y2).texture(0.0F, 1.0F).color(color);
            consumer.vertex(matrix, x2, y2).texture(1.0F, 1.0F).color(color);
            consumer.vertex(matrix, x2, y1).texture(1.0F, 0.0F).color(color);
        }

        @Override
        public RenderPipeline pipeline() {
            return glow ? GLOW_PIPELINE : PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            var texture = MinecraftClient.getInstance().getTextureManager().getTexture(TEXTURE);
            return GuiTextureCache.get(texture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
        }

        @Override
        public ScreenRect scissorArea() {
            return null;
        }
    }
}
