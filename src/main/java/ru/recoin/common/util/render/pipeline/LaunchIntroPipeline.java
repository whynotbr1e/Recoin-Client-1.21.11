package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.shaders.ShaderType;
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
import ru.recoin.mixins.DrawContextAccessor;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class LaunchIntroPipeline {
    public static final Identifier LOGO = Identifier.of("recoin", "loading/intro_logo");
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_launch_intro");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/launch_intro"))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false).build());

    public static void prepare() throws IOException {
        String vertex = readSource("vsh");
        String fragment = readSource("fsh");
        if (!RenderSystem.getDevice().precompilePipeline(PIPELINE,
                (id, type) -> type == ShaderType.VERTEX ? vertex : fragment).isValid()) {
            throw new IOException("Cannot compile startup animation");
        }
    }

    private static String readSource(String extension) throws IOException {
        String path = "/assets/recoin/shaders/core/recoin_launch_intro." + extension;
        try (var stream = LaunchIntroPipeline.class.getResourceAsStream(path)) {
            if (stream == null) throw new IOException("Missing " + path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static void draw(DrawContext context, int width, int height, float seconds, float opacity,
                            int start, int end, boolean reducedSamples) {
        if (width <= 0 || height <= 0) return;
        int time = (Math.round(seconds * 2048) << 1) | (reducedSamples ? 1 : 0);
        int color = (Math.round(255 * opacity) << 24) | (start & 0xFFFFFF);
        // The light UV pair carries the clock and the second gradient stop (RGB565).
        int stop = ((end >>> 8) & 0xF800) | ((end >>> 5) & 0x07E0) | ((end >>> 3) & 31);
        context.createNewRootLayer();
        ((DrawContextAccessor) context).recoin$getState().addSimpleElement(
                new Frame(new Matrix3x2f(context.getMatrices()), new ScreenRect(0, 0, width, height), color, time, stop));
        context.createNewRootLayer();
    }

    private record Frame(Matrix3x2f matrix, ScreenRect bounds, int color, int time, int stop) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer consumer) {
            int w = bounds.width(), h = bounds.height();
            float x = 0.5F * w / h;
            consumer.vertex(matrix, 0, 0).texture(-x, -0.5F).color(color).light(time, stop);
            consumer.vertex(matrix, 0, h).texture(-x, 0.5F).color(color).light(time, stop);
            consumer.vertex(matrix, w, h).texture(x, 0.5F).color(color).light(time, stop);
            consumer.vertex(matrix, w, 0).texture(x, -0.5F).color(color).light(time, stop);
        }

        @Override public RenderPipeline pipeline() { return PIPELINE; }
        @Override public ScreenRect scissorArea() { return null; }

        @Override
        public TextureSetup textureSetup() {
            var texture = MinecraftClient.getInstance().getTextureManager().getTexture(LOGO);
            return GuiTextureCache.get(texture.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
        }
    }
}
