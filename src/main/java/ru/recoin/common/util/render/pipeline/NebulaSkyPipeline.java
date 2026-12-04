package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class NebulaSkyPipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/nebula_sky");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/nebula_sky"))
            .withVertexShader(SHADER).withFragmentShader(SHADER)
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("SkyShaderData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build());
    private static final NebulaSkyPipeline INSTANCE = new NebulaSkyPipeline();
    private static final long START = System.nanoTime();
    private GpuBuffer uniform;
    private GpuBuffer vertex;

    public static NebulaSkyPipeline getInstance() {
        return INSTANCE;
    }

    public void draw(Framebuffer target, Camera camera, float fov, int primary, int secondary) {
        if (target == null || target.getColorAttachmentView() == null || camera == null) return;
        var device = RenderSystem.getDevice();
        if (uniform == null) {
            uniform = device.createBuffer(() -> "recoin:nebula_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 160);
            vertex = device.createBuffer(() -> "recoin:nebula_vertex", GpuBuffer.USAGE_VERTEX, 4);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.malloc(160);
            data.putFloat(target.textureWidth).putFloat(target.textureHeight)
                    .putFloat((System.nanoTime() - START) / 1.0E9F).putFloat(1.0F);
            data.putFloat(1.15F).putFloat(0.92F).putFloat(fov).putFloat(0.0F);
            var rotation = camera.getRotation();
            data.putFloat(rotation.x()).putFloat(rotation.y()).putFloat(rotation.z()).putFloat(rotation.w());
            color(data, 0x10172F);
            color(data, 0x595B83);
            color(data, primary);
            color(data, secondary);
            color(data, 0xFFF0CB);
            color(data, 0x8998BB);
            data.putFloat(0.0F).putFloat(1.0F).putFloat(0.0F).putFloat(0.0F);
            data.flip();
            var encoder = device.createCommandEncoder();
            encoder.writeToBuffer(uniform.slice(), data);
            try (var pass = encoder.createRenderPass(() -> "recoin:nebula_sky",
                    target.getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(PIPELINE);
                pass.setVertexBuffer(0, vertex);
                pass.setUniform("SkyShaderData", uniform);
                pass.draw(0, 3);
            }
        }
    }

    private static void color(ByteBuffer data, int color) {
        data.putFloat((color >> 16 & 255) / 255.0F).putFloat((color >> 8 & 255) / 255.0F)
                .putFloat((color & 255) / 255.0F).putFloat(1.0F);
    }
}
