package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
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

public class HandEffectPipeline {
    private static final long TIME_WRAP_NANOS = 180_000_000_000L;
    private static final Identifier PIPELINE_ID = Identifier.of("recoin", "pipeline/hand_effect");
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_hand_effect");
    private static final int BUFFER_SIZE = 64;

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0, 0, 0);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private static final RenderPipeline PIPELINE = createPipeline(false);
    private static final RenderPipeline AURA_PIPELINE = createPipeline(true);

    private static RenderPipeline createPipeline(boolean aura) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(aura ? Identifier.of("recoin", "pipeline/hand_aura") : PIPELINE_ID)
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("HandEffectData", UniformType.UNIFORM_BUFFER)
                    .withSampler("SceneSampler")
                    .withSampler("SceneBeforeSampler")
                    .withSampler("MaskSampler")
                    .withSampler("GlowSampler")
                    .withSampler("CoverageSampler")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false);
        if (aura) builder.withShaderDefine("AURA_ONLY");
        return RenderPipelines.register(builder.build());
    }

    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;
    private boolean initialized;
    private final MaskCoveragePipeline auraCoverage = new MaskCoveragePipeline();

    private void ensureInitialized() {
        if (initialized) return;

        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        ByteBuffer dummyData = MemoryUtil.memAlloc(4);
        dummyData.putInt(0);
        dummyData.flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "recoin:hand_effect_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummyData
        );
        MemoryUtil.memFree(dummyData);
        initialized = true;
    }

    public void composite(GpuTextureView targetView, GpuTextureView sceneBeforeView,
                          GpuTextureView sceneView, GpuTextureView maskView, GpuTextureView glowView,
                          int width, int height, int mode, int color1, int color2, float intensity, float speed,
                          float glowRadius, float glowDispersion, boolean glowFill) {
        ensureInitialized();
        GpuTextureView coverageView = mode == 16 ? auraCoverage.draw(glowView, true) : glowView;
        prepareUniformData(width, height, mode, color1, color2, intensity, speed, glowRadius, glowDispersion, glowFill);


        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice effectUniform1 = EffectUniforms.write(dataBuffer);

        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "recoin:hand_effect_pass",
                targetView,
                OptionalInt.empty())) {
            renderPass.setPipeline(mode == 16 ? AURA_PIPELINE : PIPELINE);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            renderPass.bindTexture("SceneSampler", sceneView, linearSampler);
            renderPass.bindTexture("SceneBeforeSampler", sceneBeforeView, linearSampler);
            renderPass.bindTexture("MaskSampler", maskView, linearSampler);
            renderPass.bindTexture("GlowSampler", glowView, linearSampler);
            renderPass.bindTexture("CoverageSampler", coverageView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("HandEffectData", effectUniform1);
            renderPass.draw(0, 6);
        }
    }

    private void prepareUniformData(int width, int height, int mode, int color1, int color2, float intensity, float speed,
                                    float glowRadius, float glowDispersion, boolean glowFill) {
        dataBuffer.clear();
        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);
        float wrappedTime = (System.nanoTime() % TIME_WRAP_NANOS) / 1_000_000_000.0F;
        dataBuffer.putFloat(wrappedTime * Math.max(0.01F, speed));
        dataBuffer.putFloat(mode);

        putColor(color1);
        putColor(color2);

        dataBuffer.putFloat(intensity);
        dataBuffer.putFloat(glowRadius);
        dataBuffer.putFloat(glowDispersion);
        dataBuffer.putFloat(glowFill ? 1.0F : 0.0F);
        dataBuffer.flip();
    }

    private void putColor(int color) {
        dataBuffer.putFloat(((color >> 16) & 0xFF) / 255.0F);
        dataBuffer.putFloat(((color >> 8) & 0xFF) / 255.0F);
        dataBuffer.putFloat((color & 0xFF) / 255.0F);
        dataBuffer.putFloat(((color >> 24) & 0xFF) / 255.0F);
    }

    public void close() {
        auraCoverage.close();
        if (dummyVertexBuffer != null) {
            dummyVertexBuffer.close();
            dummyVertexBuffer = null;
        }
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
        }
        initialized = false;
    }
}
