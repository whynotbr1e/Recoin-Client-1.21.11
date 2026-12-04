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

public final class WetWorldPipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/wet_world");
    private static final BlendFunction REPLACE_BLEND = new BlendFunction(
            SourceFactor.ONE, DestFactor.ZERO,
            SourceFactor.ONE, DestFactor.ZERO
    );

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("recoin", "pipeline/wet_world"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withSampler("Sampler1")
                    .withBlend(REPLACE_BLEND)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());

    private static final int BUFFER_SIZE = 288;

    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertex;
    private ByteBuffer data;
    private GpuTexture copyTexture;
    private GpuTextureView copyView;
    private int lastWidth, lastHeight;

    public void draw(Matrix4f proj, Matrix4f invProj, Matrix4f viewRot, Vector3f camPos, float fov, float time) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachmentView() == null
                || fb.textureWidth <= 0 || fb.textureHeight <= 0) return;

        ensure();
        int w = fb.textureWidth, h = fb.textureHeight;
        ensureTextures(w, h);

        float fogStart = 16.0F * 12.0F * 0.75F;
        float fogEnd = 16.0F * 12.0F;
        if (client.options != null) {
            int viewDist = client.options.getClampedViewDistance();
            fogEnd = viewDist * 16.0F;
            fogStart = fogEnd * 0.75F;
        }

        data.clear();
        invProj.get(data);
        data.position(data.position() + 64);
        proj.get(data);
        data.position(data.position() + 64);
        viewRot.get(data);
        data.position(data.position() + 64);
        data.putFloat(camPos.x).putFloat(camPos.y).putFloat(camPos.z).putFloat(fov);
        data.putFloat((float) w).putFloat((float) h).putFloat(0.0F).putFloat(0.0F);
        data.putFloat(0.85F).putFloat(0.30F).putFloat(time).putFloat(0.0F);
        data.putFloat(2.0F).putFloat(1.0F).putFloat(1.0F).putFloat(0.0F);
        data.putFloat(fogStart).putFloat(fogEnd).putFloat(0.0F).putFloat(0.0F);
        data.putFloat(0.0F).putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);
        data.flip();

        int sz = data.remaining();
        if (uniformBuffer == null || uniformBuffer.size() < sz) {
            if (uniformBuffer != null) uniformBuffer.close();
            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:wet_world_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, sz);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), copyTexture, 0, 0, 0, 0, 0, w, h);
        encoder.writeToBuffer(uniformBuffer.slice(), data);

        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "recoin:wet_world_pass",
                fb.getColorAttachmentView(),
                OptionalInt.empty())) {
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
        ByteBuffer d = MemoryUtil.memAlloc(4).putInt(0).flip();
        dummyVertex = RenderSystem.getDevice().createBuffer(() -> "recoin:wet_world_vertex",
                GpuBuffer.USAGE_VERTEX, d);
        MemoryUtil.memFree(d);
    }

    private void ensureTextures(int w, int h) {
        if (copyTexture != null && lastWidth == w && lastHeight == h) return;
        if (copyView != null) { copyView.close(); copyView = null; }
        if (copyTexture != null) { copyTexture.close(); copyTexture = null; }

        copyTexture = RenderSystem.getDevice().createTexture(() -> "recoin:wet_world_copy",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, w, h, 1, 1);
        copyView = RenderSystem.getDevice().createTextureView(copyTexture);

        lastWidth = w;
        lastHeight = h;
    }
}
