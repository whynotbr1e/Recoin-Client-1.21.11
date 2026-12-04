package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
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
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class SaturationPipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_saturation");
    private static final BlendFunction REPLACE_BLEND = new BlendFunction(
            SourceFactor.ONE, DestFactor.ZERO,
            SourceFactor.ONE, DestFactor.ZERO
    );
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/saturation"))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("SaturationData", UniformType.UNIFORM_BUFFER)
                    .withSampler("MainSampler")
                    .withBlend(REPLACE_BLEND)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final SaturationPipeline INSTANCE = new SaturationPipeline();

    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;
    private GpuTexture copyTexture;
    private GpuTextureView copyView;
    private int lastWidth;
    private int lastHeight;

    private SaturationPipeline() {
    }

    public static void render(float saturation) {
        INSTANCE.draw(saturation);
    }

    public static void close() {
        INSTANCE.release();
    }

    private void draw(float saturation) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer framebuffer = client.getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachment() == null
                || framebuffer.getColorAttachmentView() == null) return;

        ensureInitialized();
        ensureTextures(framebuffer.textureWidth, framebuffer.textureHeight);

        dataBuffer.clear();
        dataBuffer.putFloat(Math.max(0.0F, Math.min(3.0F, saturation)));
        dataBuffer.putFloat(0.0F);
        dataBuffer.putFloat(0.0F).putFloat(0.0F).flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(framebuffer.getColorAttachment(), copyTexture,
                0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
        encoder.writeToBuffer(uniformBuffer.slice(), dataBuffer);

        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        try (RenderPass pass = encoder.createRenderPass(
                () -> "recoin:saturation_pass",
                framebuffer.getColorAttachmentView(),
                OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, dummyVertexBuffer);
            pass.bindTexture("MainSampler", copyView, sampler);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("SaturationData", uniformBuffer);
            pass.draw(0, 6);
        }
    }

    private void ensureInitialized() {
        if (dataBuffer != null) return;
        dataBuffer = MemoryUtil.memAlloc(16);
        uniformBuffer = RenderSystem.getDevice().createBuffer(
                () -> "recoin:saturation_uniform",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                16);
        ByteBuffer dummy = MemoryUtil.memAlloc(4).putInt(0).flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "recoin:saturation_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummy);
        MemoryUtil.memFree(dummy);
    }

    private void ensureTextures(int width, int height) {
        if (copyTexture != null && width == lastWidth && height == lastHeight) return;
        if (copyView != null) copyView.close();
        if (copyTexture != null) copyTexture.close();
        copyTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:saturation_copy",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8,
                width,
                height,
                1,
                1);
        copyView = RenderSystem.getDevice().createTextureView(copyTexture);
        lastWidth = width;
        lastHeight = height;
    }

    private void release() {
        if (copyView != null) copyView.close();
        if (copyTexture != null) copyTexture.close();
        if (uniformBuffer != null) uniformBuffer.close();
        if (dummyVertexBuffer != null) dummyVertexBuffer.close();
        if (dataBuffer != null) MemoryUtil.memFree(dataBuffer);
        copyView = null;
        copyTexture = null;
        uniformBuffer = null;
        dummyVertexBuffer = null;
        dataBuffer = null;
        lastWidth = 0;
        lastHeight = 0;
    }
}
