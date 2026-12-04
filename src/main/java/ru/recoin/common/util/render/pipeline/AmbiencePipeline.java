package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class AmbiencePipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_ambience");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("recoin", "pipeline/ambience"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withSampler("Sampler1")
                    .withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());
    private static final int BUFFER_SIZE = 256;

    private final Matrix4f inverseProjection = new Matrix4f();
    private final Matrix4f cameraRotation = new Matrix4f();
    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertex;
    private ByteBuffer data;
    private GpuTexture copyTexture;
    private GpuTextureView copyView;
    private int lastWidth, lastHeight;

    public void draw(Matrix4f projection, Camera camera, float time, float sunX, float sunY, float sunZ, float day,
                     float rays, float fog, float night, float slowMo) {
        Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachmentView() == null
                || fb.textureWidth <= 0 || fb.textureHeight <= 0) return;
        ensure();
        int w = fb.textureWidth, h = fb.textureHeight;
        ensureTextures(w, h);

        inverseProjection.set(projection).invert();
        cameraRotation.rotation(camera.getRotation());
        Vec3d cam = camera.getCameraPos();
        data.clear();
        inverseProjection.get(data);
        data.position(data.position() + 64);
        projection.get(data);
        data.position(data.position() + 64);
        cameraRotation.get(data);
        data.position(data.position() + 64);
        data.putFloat((float) cam.x).putFloat((float) cam.y).putFloat((float) cam.z).putFloat(0.0F);
        data.putFloat(w).putFloat(h).putFloat(time).putFloat(0.0F);
        data.putFloat(sunX).putFloat(sunY).putFloat(sunZ).putFloat(day);
        data.putFloat(rays).putFloat(fog).putFloat(night).putFloat(slowMo);
        data.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), copyTexture, 0, 0, 0, 0, 0, w, h);
        encoder.writeToBuffer(uniformBuffer.slice(), data);
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:ambience", fb.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, dummyVertex);
            pass.bindTexture("Sampler0", copyView, linear);
            pass.bindTexture("Sampler1", fb.getDepthAttachmentView(), nearest);
            pass.setUniform("Uniforms", uniformBuffer);
            pass.draw(0, 3);
        }
    }

    private void ensure() {
        if (data != null) return;
        data = MemoryUtil.memAlloc(BUFFER_SIZE);
        uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "recoin:ambience_uniform",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, BUFFER_SIZE);
        ByteBuffer dummy = MemoryUtil.memAlloc(4).putInt(0).flip();
        dummyVertex = RenderSystem.getDevice().createBuffer(() -> "recoin:ambience_vertex", GpuBuffer.USAGE_VERTEX, dummy);
        MemoryUtil.memFree(dummy);
    }

    private void ensureTextures(int w, int h) {
        if (copyTexture != null && lastWidth == w && lastHeight == h) return;
        if (copyView != null) copyView.close();
        if (copyTexture != null) copyTexture.close();
        copyTexture = RenderSystem.getDevice().createTexture(() -> "recoin:ambience_copy",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, w, h, 1, 1);
        copyView = RenderSystem.getDevice().createTextureView(copyTexture);
        lastWidth = w;
        lastHeight = h;
    }
}
