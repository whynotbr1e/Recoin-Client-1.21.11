package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class ScanWorldPipeline implements AutoCloseable {
    public static final int MAX_PULSES = 12;
    private static final int HEADER_BYTES = 112;
    private static final int UNIFORM_BYTES = HEADER_BYTES + 32 * MAX_PULSES;
    private static final Identifier SHADER = Identifier.of("recoin", "core/scan_world");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/scan_world"))
            .withVertexShader(SHADER).withFragmentShader(SHADER)
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("ScanWave", UniformType.UNIFORM_BUFFER).withSampler("WorldDepth")
            .withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE))
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
            .build());

    private ByteBuffer data;
    private GpuBuffer uniform;
    private GpuBuffer vertex;

    public ByteBuffer begin(Matrix4f inverse, Vec3d camera, int mode, float width, int color, float time, int count) {
        if (data == null) {
            data = MemoryUtil.memCalloc(UNIFORM_BYTES);
            var device = RenderSystem.getDevice();
            uniform = device.createBuffer(() -> "recoin:scan_world_uniform", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM_BYTES);
            vertex = device.createBuffer(() -> "recoin:scan_world_vertex", GpuBuffer.USAGE_VERTEX, 4);
        }
        data.clear();
        inverse.get(0, data);
        data.position(64);
        data.putFloat((color >>> 16 & 255) / 255F).putFloat((color >>> 8 & 255) / 255F)
                .putFloat((color & 255) / 255F).putFloat((color >>> 24) / 255F);
        data.putFloat(width).putFloat(time).putFloat(mode).putFloat(count);
        // Grid positions stay block-aligned without sending large coordinates to the GPU.
        data.putFloat((float) (camera.x % 256)).putFloat((float) (camera.y % 256)).putFloat((float) (camera.z % 256)).putFloat(0);
        return data;
    }

    public void draw(Framebuffer target) {
        if (target == null || target.getDepthAttachmentView() == null || target.getColorAttachmentView() == null) return;
        data.position(0).limit(UNIFORM_BYTES);
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(uniform.slice(), data);
        try (var pass = encoder.createRenderPass(() -> "recoin:scan_world", target.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, vertex);
            pass.setUniform("ScanWave", uniform);
            pass.bindTexture("WorldDepth", target.getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.draw(0, 3);
        }
    }

    @Override
    public void close() {
        if (vertex != null) vertex.close();
        if (uniform != null) uniform.close();
        if (data != null) MemoryUtil.memFree(data);
        vertex = null;
        uniform = null;
        data = null;
    }
}
