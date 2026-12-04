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
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class SkyLightningPipeline {
    public static final int MAX_BOLTS = 4;
    private static final int SIZE = (6 + MAX_BOLTS * 2) * 16;
    private static final Identifier SHADER = Identifier.of("minecraft", "core/sky_lightning");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/sky_lightning"))
            .withVertexShader(SHADER).withFragmentShader(SHADER)
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("LightningData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.ADDITIVE)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build());
    private static final SkyLightningPipeline INSTANCE = new SkyLightningPipeline();
    private static final long START = System.nanoTime();
    private GpuBuffer uniform;
    private GpuBuffer vertex;

    public static SkyLightningPipeline getInstance() {
        return INSTANCE;
    }

    public void draw(Framebuffer target, float yaw, float pitch, float fov, int color, float width,
                     int branches, int count, float[] boltA, float[] boltB) {
        if (target == null || target.getColorAttachmentView() == null || count <= 0) return;
        var device = RenderSystem.getDevice();
        if (uniform == null) {
            uniform = device.createBuffer(() -> "recoin:sky_lightning_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
            vertex = device.createBuffer(() -> "recoin:sky_lightning_vertex", GpuBuffer.USAGE_VERTEX, 4);
        }
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        float sinYaw = (float) Math.sin(yawRad);
        float cosYaw = (float) Math.cos(yawRad);
        float sinPitch = (float) Math.sin(pitchRad);
        float cosPitch = (float) Math.cos(pitchRad);
        float fx = -sinYaw * cosPitch, fy = -sinPitch, fz = cosYaw * cosPitch;
        float rx = -cosYaw, ry = 0.0F, rz = -sinYaw;
        float ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.malloc(SIZE);
            data.putFloat(target.textureWidth).putFloat(target.textureHeight)
                    .putFloat((System.nanoTime() - START) / 1.0E9F)
                    .putFloat((float) Math.tan(Math.toRadians(fov) * 0.5));
            data.putFloat(fx).putFloat(fy).putFloat(fz).putFloat(0.0F);
            data.putFloat(rx).putFloat(ry).putFloat(rz).putFloat(0.0F);
            data.putFloat(ux).putFloat(uy).putFloat(uz).putFloat(0.0F);
            data.putFloat((color >> 16 & 255) / 255.0F).putFloat((color >> 8 & 255) / 255.0F)
                    .putFloat((color & 255) / 255.0F).putFloat(width);
            data.putFloat(branches).putFloat(0.0F).putFloat(Math.min(count, MAX_BOLTS)).putFloat(0.0F);
            for (int i = 0; i < MAX_BOLTS * 4; i++) data.putFloat(boltA[i]);
            for (int i = 0; i < MAX_BOLTS * 4; i++) data.putFloat(boltB[i]);
            data.flip();
            var encoder = device.createCommandEncoder();
            encoder.writeToBuffer(uniform.slice(), data);
            try (var pass = encoder.createRenderPass(() -> "recoin:sky_lightning",
                    target.getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(PIPELINE);
                pass.setVertexBuffer(0, vertex);
                pass.setUniform("LightningData", uniform);
                pass.draw(0, 3);
            }
        }
    }
}
