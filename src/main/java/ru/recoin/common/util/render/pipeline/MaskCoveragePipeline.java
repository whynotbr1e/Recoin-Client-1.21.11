package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class MaskCoveragePipeline implements AutoCloseable {
    private static final RenderPipeline ALPHA_PIPELINE = pipeline("alpha", null);
    private static final RenderPipeline RED_PIPELINE = pipeline("red", "MASK_RED");
    private static final RenderPipeline RGB_PIPELINE = pipeline("rgb", "MASK_RGB");
    private GpuTexture texture;
    private GpuTextureView view;
    private GpuBuffer vertex;

    private static RenderPipeline pipeline(String name, String define) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(Identifier.of("recoin", "pipeline/mask_coverage_" + name))
                .withVertexShader(Identifier.of("recoin", "core/recoin_shader_esp_glow"))
                .withFragmentShader(Identifier.of("recoin", "core/recoin_shader_esp_coverage"))
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .withSampler("MaskSampler")
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false).withCull(false);
        if (define != null) builder.withShaderDefine(define);
        return RenderPipelines.register(builder.build());
    }

    public GpuTextureView draw(GpuTextureView source, boolean red) {
        return draw(source, red ? RED_PIPELINE : ALPHA_PIPELINE);
    }

    GpuTextureView drawRgb(GpuTextureView source) {
        return draw(source, RGB_PIPELINE);
    }

    private GpuTextureView draw(GpuTextureView source, RenderPipeline pipeline) {
        int width = (source.getWidth(0) + 15) / 16;
        int height = (source.getHeight(0) + 15) / 16;
        if (view == null || view.getWidth(0) != width || view.getHeight(0) != height) {
            if (view != null) view.close();
            if (texture != null) texture.close();
            texture = RenderSystem.getDevice().createTexture(() -> "recoin:mask_coverage",
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RED8, width, height, 1, 1);
            view = RenderSystem.getDevice().createTextureView(texture);
        }
        if (vertex == null) {
            ByteBuffer dummy = MemoryUtil.memAlloc(4).putInt(0).flip();
            try {
                vertex = RenderSystem.getDevice().createBuffer(() -> "recoin:mask_coverage_vertex", GpuBuffer.USAGE_VERTEX, dummy);
            } finally {
                MemoryUtil.memFree(dummy);
            }
        }
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "recoin:mask_coverage_pass", view, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setVertexBuffer(0, vertex);
            pass.bindTexture("MaskSampler", source, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.draw(0, 6);
        }
        return view;
    }

    @Override
    public void close() {
        if (view != null) view.close();
        if (texture != null) texture.close();
        if (vertex != null) vertex.close();
        view = null;
        texture = null;
        vertex = null;
    }
}
