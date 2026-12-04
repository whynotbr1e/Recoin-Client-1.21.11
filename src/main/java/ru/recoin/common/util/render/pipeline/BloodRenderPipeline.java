package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class BloodRenderPipeline implements AutoCloseable {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_blood");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/blood"))
            .withVertexShader(SHADER).withFragmentShader(SHADER)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("BloodScene", UniformType.UNIFORM_BUFFER)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).withBlend(BlendFunction.TRANSLUCENT).build());
    private final GpuBuffer[] vertices = new GpuBuffer[3];
    private final GpuBuffer[] indices = new GpuBuffer[3];
    private final GpuBuffer[] uniforms = new GpuBuffer[3];
    private final ByteBuffer data = MemoryUtil.memAlloc(96);
    private int frame;

    public void draw(ByteBuffer geometry, ByteBuffer indexData, int indexCount, Matrix4f viewProjection, Vec3d camera, long worldTime, float rain) {
        var framebuffer = MinecraftClient.getInstance().getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachmentView() == null
                || framebuffer.getDepthAttachmentView() == null) return;
        int slot = frame;
        frame = (frame + 1) % vertices.length;
        if (vertices[slot] == null || vertices[slot].size() < geometry.remaining()) {
            if (vertices[slot] != null) vertices[slot].close();
            int capacity = Math.max(65536, Integer.highestOneBit(geometry.remaining() - 1) << 1);
            vertices[slot] = RenderSystem.getDevice().createBuffer(() -> "recoin:blood_vertices",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, capacity);
        }
        if (indices[slot] == null || indices[slot].size() < indexData.remaining()) {
            if (indices[slot] != null) indices[slot].close();
            int capacity = Math.max(65536, Integer.highestOneBit(indexData.remaining() - 1) << 1);
            indices[slot] = RenderSystem.getDevice().createBuffer(() -> "recoin:blood_indices",
                    GpuBuffer.USAGE_INDEX | GpuBuffer.USAGE_COPY_DST, capacity);
        }
        if (uniforms[slot] == null) uniforms[slot] = RenderSystem.getDevice().createBuffer(() -> "recoin:blood_scene",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, data.capacity());
        double phase = Math.floorMod(worldTime, 24000L) / 24000.0 * Math.PI * 2.0;
        float sunHeight = (float) Math.sin(phase);
        float direction = sunHeight >= 0.0F ? 1.0F : -1.0F;
        data.clear();
        viewProjection.get(data);
        data.position(64);
        data.putFloat((float) Math.cos(phase) * direction).putFloat(sunHeight * direction).putFloat(0.30F)
                .putFloat((sunHeight >= 0.0F ? 1.0F : 0.12F) * (1.0F - rain * 0.65F));
        data.putFloat((float) (camera.x % 64.0)).putFloat((float) (camera.y % 64.0))
                .putFloat((float) (camera.z % 64.0)).putFloat(64.0F).flip();
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(vertices[slot].slice(0, geometry.remaining()), geometry);
        encoder.writeToBuffer(indices[slot].slice(0, indexData.remaining()), indexData);
        encoder.writeToBuffer(uniforms[slot].slice(), data);
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:blood_pass",
                framebuffer.getColorAttachmentView(), OptionalInt.empty(),
                framebuffer.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setUniform("BloodScene", uniforms[slot]);
            pass.setVertexBuffer(0, vertices[slot]);
            pass.setIndexBuffer(indices[slot], VertexFormat.IndexType.INT);
            pass.drawIndexed(0, 0, indexCount, 1);
        }
    }

    @Override
    public void close() {
        for (int i = 0; i < vertices.length; i++) {
            if (vertices[i] != null) vertices[i].close();
            if (uniforms[i] != null) uniforms[i].close();
            if (indices[i] != null) indices[i].close();
            vertices[i] = null;
            indices[i] = null;
            uniforms[i] = null;
        }
        MemoryUtil.memFree(data);
    }
}
