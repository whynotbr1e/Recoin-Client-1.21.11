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
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class WinterPipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/winter");
    private static final BlendFunction REPLACE_BLEND = new BlendFunction(
            SourceFactor.ONE, DestFactor.ZERO,
            SourceFactor.ONE, DestFactor.ZERO
    );

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("recoin", "pipeline/winter"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withSampler("Sampler1")
                    .withBlend(REPLACE_BLEND)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());

    private static final int BUFFER_SIZE = 544;

    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertex;
    private ByteBuffer data;
    private GpuTexture copyTexture;
    private GpuTextureView copyView;
    private GpuTexture copyDepthTexture;
    private GpuTextureView copyDepthView;
    private int lastWidth, lastHeight;

    public void draw(Matrix4f proj, Matrix4f invProj, Matrix4f viewRot, Vector3f camPos, float fov,
                     float time, float snowAmount, float sparkleIntensity, float darkening,
                     float vignette, float snowThreshold, float coldGrading) {
        draw(proj, invProj, viewRot, camPos, fov, time, snowAmount, sparkleIntensity, darkening, vignette, snowThreshold, coldGrading,
                0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, null, 0);
    }

    public void draw(Matrix4f proj, Matrix4f invProj, Matrix4f viewRot, Vector3f camPos, float fov,
                     float time, float snowAmount, float sparkleIntensity, float darkening,
                     float vignette, float snowThreshold, float coldGrading,
                     float fogStart, float fogEnd, float fogActive,
                     float fogR, float fogG, float fogB, float fogA) {
        draw(proj, invProj, viewRot, camPos, fov, time, snowAmount, sparkleIntensity, darkening, vignette, snowThreshold, coldGrading,
                fogStart, fogEnd, fogActive, fogR, fogG, fogB, fogA, null, 0);
    }

    public void draw(Matrix4f proj, Matrix4f invProj, Matrix4f viewRot, Vector3f camPos, float fov,
                     float time, float snowAmount, float sparkleIntensity, float darkening,
                     float vignette, float snowThreshold, float coldGrading,
                     float fogStart, float fogEnd, float fogActive,
                     float fogR, float fogG, float fogB, float fogA,
                     float[] playersData, int playerCount) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null) return;

        ensure();
        int w = fb.textureWidth, h = fb.textureHeight;
        ensureTextures(w, h);

        data.clear();
        invProj.get(data);
        data.position(data.position() + 64);
        proj.get(data);
        data.position(data.position() + 64);
        viewRot.get(data);
        data.position(data.position() + 64);
        data.putFloat(camPos.x).putFloat(camPos.y).putFloat(camPos.z).putFloat(fov);
        data.putFloat((float) w).putFloat((float) h).putFloat(0.0F).putFloat(0.0F);
        data.putFloat(snowAmount).putFloat(sparkleIntensity).putFloat(time).putFloat(darkening);
        data.putFloat(vignette).putFloat(snowThreshold).putFloat(coldGrading).putFloat((float) playerCount);
        data.putFloat(fogStart).putFloat(fogEnd).putFloat(fogActive).putFloat(0.0F);
        data.putFloat(fogR).putFloat(fogG).putFloat(fogB).putFloat(fogA);
        for (int i = 0; i < 64; i++) {
            data.putFloat(playersData != null && i < playersData.length ? playersData[i] : 0.0F);
        }
        data.flip();

        int sz = data.remaining();
        if (uniformBuffer == null || uniformBuffer.size() < sz) {
            if (uniformBuffer != null) uniformBuffer.close();
            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:winter_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, sz);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), copyTexture, 0, 0, 0, 0, 0, w, h);
        if (fb.getDepthAttachment() != null && copyDepthTexture != null) {
            encoder.copyTextureToTexture(fb.getDepthAttachment(), copyDepthTexture, 0, 0, 0, 0, 0, w, h);
        }
        encoder.writeToBuffer(uniformBuffer.slice(), data);

        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "recoin:winter_pass",
                fb.getColorAttachmentView(),
                OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, dummyVertex);
            pass.bindTexture("Sampler0", copyView, linear);
            pass.bindTexture("Sampler1", copyDepthView != null ? copyDepthView : copyView, nearest);
            pass.setUniform("Uniforms", uniformBuffer);
            pass.draw(0, 6);
        }
    }

    private void ensure() {
        if (data != null) return;
        data = MemoryUtil.memAlloc(BUFFER_SIZE);
        ByteBuffer d = MemoryUtil.memAlloc(4).putInt(0).flip();
        dummyVertex = RenderSystem.getDevice().createBuffer(() -> "recoin:winter_vertex",
                GpuBuffer.USAGE_VERTEX, d);
        MemoryUtil.memFree(d);
    }

    private void ensureTextures(int w, int h) {
        if (copyTexture != null && lastWidth == w && lastHeight == h) return;
        if (copyView != null) { copyView.close(); copyView = null; }
        if (copyTexture != null) { copyTexture.close(); copyTexture = null; }
        if (copyDepthView != null) { copyDepthView.close(); copyDepthView = null; }
        if (copyDepthTexture != null) { copyDepthTexture.close(); copyDepthTexture = null; }

        copyTexture = RenderSystem.getDevice().createTexture(() -> "recoin:winter_copy",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, w, h, 1, 1);
        copyView = RenderSystem.getDevice().createTextureView(copyTexture);

        copyDepthTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:winter_depth",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.DEPTH32, w, h, 1, 1);
        copyDepthView = RenderSystem.getDevice().createTextureView(copyDepthTexture);

        lastWidth = w;
        lastHeight = h;
    }
}
