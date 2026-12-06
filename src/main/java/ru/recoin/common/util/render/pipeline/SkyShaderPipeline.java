package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class SkyShaderPipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_custom_sky");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/custom_sky"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("SkyData", UniformType.UNIFORM_BUFFER)
                    .withoutBlend()
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());
    private static final Vector4f MODULATOR = new Vector4f(1, 1, 1, 1);
    private static final Vector3f OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE = new Matrix4f();
    private static final SkyShaderPipeline INSTANCE = new SkyShaderPipeline();
    private GpuBuffer uniform;
    private GpuBuffer vertex;
    private int vertexCount;
    private ByteBuffer data;

    public static SkyShaderPipeline getInstance() { return INSTANCE; }

    public void draw(Framebuffer target, int mode, float yaw, float pitch, float fov, int fogColor,
                     boolean fogEnabled, int shaderColor) {
        draw(target, mode, yaw, pitch, fov, fogColor, fogEnabled, shaderColor,
                0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    public void draw(Framebuffer target, int mode, float yaw, float pitch, float fov, int fogColor,
                     boolean fogEnabled, int shaderColor, float windSpeed, float windDirection,
                     float fogDensity, float horizonDissolve, float skyLift, float edgeSoftness) {
        if (target == null || target.getColorAttachmentView() == null) return;
        ensure();
        data.clear();
        data.putFloat(target.textureWidth).putFloat(target.textureHeight)
                .putFloat((System.nanoTime() % 100_000_000_000L) / 1_000_000_000.0F).putFloat(mode);
        data.putFloat(yaw).putFloat(pitch).putFloat(fov).putFloat(0);
        data.putFloat(((fogColor >> 16) & 255) / 255.0F)
                .putFloat(((fogColor >> 8) & 255) / 255.0F)
                .putFloat((fogColor & 255) / 255.0F)
                .putFloat(fogEnabled ? 1.0F : 0.0F);
        data.putFloat(((shaderColor >> 16) & 255) / 255.0F)
                .putFloat(((shaderColor >> 8) & 255) / 255.0F)
                .putFloat((shaderColor & 255) / 255.0F)
                .putFloat(1.0F);
        data.putFloat(windSpeed).putFloat(windDirection).putFloat(fogDensity).putFloat(horizonDissolve);
        data.putFloat(skyLift).putFloat(edgeSoftness).putFloat(0.0F).putFloat(0.0F);
        data.flip();
        if (uniform == null) {
            uniform = RenderSystem.getDevice().createBuffer(() -> "recoin:custom_sky_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, data.remaining());
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(uniform.slice(), data);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), MODULATOR, OFFSET, TEXTURE);
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:custom_sky_pass",
                target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE); pass.setVertexBuffer(0, vertex);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms); pass.setUniform("SkyData", uniform);
            pass.draw(0, vertexCount);
        }
    }

    private void ensure() {
        if (data == null) data = MemoryUtil.memAlloc(96);
        if (vertex != null) return;
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES,
                VertexFormats.POSITION);
        for (int ring = 0; ring < 20; ring++) {
            float y0 = -1.0F + 2.0F * ring / 20.0F;
            float y1 = -1.0F + 2.0F * (ring + 1) / 20.0F;
            for (int segment = 0; segment < 64; segment++) {
                float u0 = segment / 64.0F;
                float u1 = (segment + 1) / 64.0F;
                vertex(builder, u0, y0); vertex(builder, u1, y0); vertex(builder, u1, y1);
                vertex(builder, u1, y1); vertex(builder, u0, y1); vertex(builder, u0, y0);
            }
        }
        try (var built = builder.end()) {
            vertexCount = built.getDrawParameters().vertexCount();
            vertex = RenderSystem.getDevice().createBuffer(() -> "recoin:custom_sky_dome",
                    GpuBuffer.USAGE_VERTEX, built.getBuffer());
        }
    }

    public void close() {
        if (vertex != null) {
            vertex.close();
            vertex = null;
        }
        if (uniform != null) {
            uniform.close();
            uniform = null;
        }
        if (data != null) {
            MemoryUtil.memFree(data);
            data = null;
        }
    }

    private void vertex(BufferBuilder builder, float u, float y) {
        float angle = u * (float) (Math.PI * 2.0);
        float radius = (float) Math.sqrt(Math.max(0.0F, 1.0F - y * y));
        builder.vertex((float) Math.cos(angle) * radius * 128.0F, y * 128.0F,
                (float) Math.sin(angle) * radius * 128.0F);
    }
}
