package ru.recoin.compat.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import ru.recoin.common.util.render.LegacyRenderSystem;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class BufferRenderer {
    private static final Identifier WHITE_TEXTURE = Identifier.of("minecraft", "textures/block/white_concrete.png");
    private static final BlendFunction SRC_ALPHA_ADDITIVE =
            new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE);
    private static final Map<PipelineKey, RenderPipeline> PIPELINES = new HashMap<>();
    private static final Map<LayerKey, RenderLayer> LAYERS = new LinkedHashMap<>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<LayerKey, RenderLayer> eldest) {
            return size() > 256;
        }
    };

    private static VertexFormat lastFormat;
    private static VertexFormat.DrawMode lastMode;
    private static int lastFlags = -1;
    private static RenderPipeline lastPipeline;
    private static RenderPipeline lastLayerPipeline;
    private static Identifier lastLayerTexture;
    private static RenderLayer lastLayer;

    private BufferRenderer() {
    }

    public static void drawWithGlobalProgram(BuiltBuffer buffer) {
        BuiltBuffer.DrawParameters parameters = buffer.getDrawParameters();
        VertexFormat format = parameters.format();
        VertexFormat.DrawMode mode = parameters.mode();
        boolean additive = LegacyRenderSystem.isAdditiveBlend();
        if (additive) {
            ru.recoin.common.util.render.HudLayer.noteHudAdditive();
        }
        boolean depthTest = LegacyRenderSystem.isDepthTestEnabled();
        boolean depthWrite = LegacyRenderSystem.isDepthWriteEnabled();
        int flags = (additive ? 4 : 0) | (depthTest ? 2 : 0) | (depthWrite ? 1 : 0);
        RenderPipeline pipeline;
        if (format == lastFormat && mode == lastMode && flags == lastFlags) {
            pipeline = lastPipeline;
        } else {
            pipeline = createPipeline(format, mode, additive, depthTest, depthWrite);
            lastFormat = format;
            lastMode = mode;
            lastFlags = flags;
            lastPipeline = pipeline;
        }
        Identifier texture = null;
        if (format == VertexFormats.POSITION_TEXTURE_COLOR || format.equals(VertexFormats.POSITION_TEXTURE_COLOR)) {
            texture = LegacyRenderSystem.getShaderTexture() != null ? LegacyRenderSystem.getShaderTexture() : WHITE_TEXTURE;
        }
        RenderLayer layer;
        if (pipeline == lastLayerPipeline && texture == lastLayerTexture && lastLayer != null) {
            layer = lastLayer;
        } else {
            LayerKey key = new LayerKey(pipeline, texture);
            layer = LAYERS.get(key);
            if (layer == null) {
                RenderSetup.Builder setup = RenderSetup.builder(pipeline).translucent().expectedBufferSize(256);
                if (texture != null) setup.texture("Sampler0", texture);
                layer = RenderLayer.of("recoin_compat_" + mode.name().toLowerCase(java.util.Locale.ROOT), setup.build());
                LAYERS.put(key, layer);
            }
            lastLayerPipeline = pipeline;
            lastLayerTexture = texture;
            lastLayer = layer;
        }
        layer.draw(buffer);
    }

    public static void draw(BuiltBuffer buffer) {
        drawWithGlobalProgram(buffer);
    }

    public static RenderLayer translucentPositionColorLayer(String name, VertexFormat.DrawMode mode, int expectedBufferSize) {
        RenderPipeline pipeline = createPipeline(VertexFormats.POSITION_COLOR, mode, false);
        return RenderLayer.of(name, RenderSetup.builder(pipeline).translucent().expectedBufferSize(expectedBufferSize).build());
    }

    public static RenderLayer translucentPositionColorDepthLayer(String name, VertexFormat.DrawMode mode, int expectedBufferSize) {
        return translucentPositionColorDepthLayer(name, mode, expectedBufferSize, true);
    }

    public static RenderLayer translucentPositionColorDepthReadLayer(String name, VertexFormat.DrawMode mode, int expectedBufferSize) {
        return translucentPositionColorDepthLayer(name, mode, expectedBufferSize, false);
    }

    private static RenderLayer translucentPositionColorDepthLayer(String name, VertexFormat.DrawMode mode, int expectedBufferSize,
                                                                  boolean depthWrite) {
        RenderPipeline pipeline = RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                .withLocation(Identifier.of("recoin", "compat_depth/" + name + "/" + mode.name().toLowerCase()
                        + (depthWrite ? "_write" : "_read")))
                .withVertexFormat(VertexFormats.POSITION_COLOR, mode)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(depthWrite)
                .withCull(false)
                .build();
        return RenderLayer.of(name, RenderSetup.builder(pipeline).translucent().expectedBufferSize(expectedBufferSize).build());
    }

    public static RenderPipeline positionColorPipeline(VertexFormat.DrawMode mode) {
        return createPipeline(VertexFormats.POSITION_COLOR, mode, false, false, false);
    }

    private static RenderPipeline createPipeline(VertexFormat format, VertexFormat.DrawMode mode, boolean additiveBlend) {
        return createPipeline(format, mode, additiveBlend, false, false);
    }

    private static RenderPipeline createPipeline(VertexFormat format, VertexFormat.DrawMode mode, boolean additiveBlend,
                                                 boolean depthTest, boolean depthWrite) {
        PipelineKey key = new PipelineKey(format, mode, additiveBlend, depthTest, depthWrite);
        RenderPipeline pipeline = PIPELINES.get(key);
        if (pipeline != null) return pipeline;
        RenderPipeline.Snippet snippet = format.equals(VertexFormats.POSITION_TEXTURE_COLOR)
                ? RenderPipelines.POSITION_TEX_COLOR_SNIPPET
                : RenderPipelines.POSITION_COLOR_SNIPPET;
        String location = "compat/" + mode.name().toLowerCase(java.util.Locale.ROOT) + "/"
                + Integer.toHexString(format.hashCode())
                + (additiveBlend ? "_add" : "_alpha")
                + (depthTest ? "_dt" : "")
                + (depthWrite ? "_dw" : "");
        pipeline = RenderPipeline.builder(snippet)
                .withLocation(Identifier.of("recoin", location))
                .withVertexFormat(format, mode)
                .withBlend(additiveBlend ? SRC_ALPHA_ADDITIVE : BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(depthTest ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(depthWrite)
                .withCull(false)
                .build();
        PIPELINES.put(key, pipeline);
        return pipeline;
    }

    private record PipelineKey(VertexFormat format, VertexFormat.DrawMode mode, boolean additive,
                               boolean depthTest, boolean depthWrite) {}

    private record LayerKey(RenderPipeline pipeline, Identifier texture) {}
}
