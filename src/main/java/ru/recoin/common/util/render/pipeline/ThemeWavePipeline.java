package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class ThemeWavePipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_theme_wave");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/theme_wave"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("WaveData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
                    .build());
    private static final Vector4f MODULATOR = new Vector4f(1, 1, 1, 1);
    private static final Vector3f OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE = new Matrix4f();
    private GpuBuffer uniform;
    private GpuBuffer vertex;
    private ByteBuffer data;

    public void draw(float x, float y, float width, float height, float progress, int color) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getFramebuffer() == null || progress < 0 || progress > 1) return;
        ensure();
        data.clear();
        data.putFloat(x).putFloat(y).putFloat(width).putFloat(height);
        data.putFloat(client.getWindow().getScaledWidth()).putFloat(client.getWindow().getScaledHeight())
                .putFloat(progress).putFloat((System.nanoTime() % 10_000_000_000L) / 1_000_000_000.0F);
        data.putFloat(((color >> 16) & 255) / 255F).putFloat(((color >> 8) & 255) / 255F)
                .putFloat((color & 255) / 255F).putFloat(((color >>> 24) & 255) / 255F);
        data.flip();
        if (uniform == null || uniform.size() < data.remaining()) {
            if (uniform != null) uniform.close();
            uniform = RenderSystem.getDevice().createBuffer(() -> "recoin:theme_wave_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, data.remaining());
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(uniform.slice(), data);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), MODULATOR, OFFSET, TEXTURE);
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:theme_wave_pass",
                client.getFramebuffer().getColorAttachmentView(), OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE); pass.setVertexBuffer(0, vertex);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms); pass.setUniform("WaveData", uniform);
            pass.draw(0, 6);
        }
    }

    private void ensure() {
        if (data != null) return;
        data = MemoryUtil.memAlloc(64);
        ByteBuffer dummy = MemoryUtil.memAlloc(4).putInt(0).flip();
        vertex = RenderSystem.getDevice().createBuffer(() -> "recoin:theme_wave_vertex", GpuBuffer.USAGE_VERTEX, dummy);
        MemoryUtil.memFree(dummy);
    }
}
