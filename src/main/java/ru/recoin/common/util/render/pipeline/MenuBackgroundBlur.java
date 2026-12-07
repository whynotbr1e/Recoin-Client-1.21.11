package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import java.nio.ByteBuffer;
import java.util.OptionalInt;

/** Full-resolution separable Gaussian blur, cached for the static menu image. */
public final class MenuBackgroundBlur {
    private static final RenderPipeline HORIZONTAL = pipeline(true), VERTICAL = pipeline(false);
    private GpuTexture source, horizontal, result;
    private GpuTextureView horizontalView, resultView;
    private GpuBuffer vertices;

    private static RenderPipeline pipeline(boolean horizontal) {
        var builder = RenderPipeline.builder()
                .withLocation(Identifier.of("recoin", "pipeline/menu_gaussian_" + (horizontal ? "horizontal" : "vertical")))
                .withVertexShader(Identifier.of("recoin", "core/menu_background_blur"))
                .withFragmentShader(Identifier.of("recoin", "core/menu_background_blur"))
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .withSampler("Sampler0").withoutBlend()
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false);
        if (horizontal) builder.withShaderDefine("HORIZONTAL");
        return RenderPipelines.register(builder.build());
    }

    public GpuTextureView view(AbstractTexture texture) {
        GpuTexture current = texture.getGlTexture();
        if (source == current && resultView != null) return resultView;
        release();
        var device = RenderSystem.getDevice();
        if (vertices == null) {
            ByteBuffer data = org.lwjgl.system.MemoryUtil.memAlloc(4);
            try {
                data.putInt(0).flip();
                vertices = device.createBuffer(() -> "recoin:menu_blur_vertices", GpuBuffer.USAGE_VERTEX, data);
            } finally { org.lwjgl.system.MemoryUtil.memFree(data); }
        }
        int width = current.getWidth(0), height = current.getHeight(0);
        int usage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
        horizontal = device.createTexture(() -> "recoin:menu_gaussian_horizontal", usage, TextureFormat.RGBA8, width, height, 1, 1);
        horizontalView = device.createTextureView(horizontal);
        result = device.createTexture(() -> "recoin:menu_gaussian_result", usage, TextureFormat.RGBA8, width, height, 1, 1);
        resultView = device.createTextureView(result);
        try {
            pass(HORIZONTAL, texture.getGlTextureView(), horizontalView);
            pass(VERTICAL, horizontalView, resultView);
            source = current;
            return resultView;
        } catch (RuntimeException | Error failure) {
            release();
            throw failure;
        }
    }

    private void pass(RenderPipeline pipeline, GpuTextureView input, GpuTextureView output) {
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "recoin:menu_gaussian", output, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setVertexBuffer(0, vertices);
            pass.bindTexture("Sampler0", input, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
    }

    private void release() {
        source = null;
        if (horizontalView != null) { horizontalView.close(); horizontalView = null; }
        if (resultView != null) { resultView.close(); resultView = null; }
        if (horizontal != null) { horizontal.close(); horizontal = null; }
        if (result != null) { result.close(); result = null; }
    }
}
