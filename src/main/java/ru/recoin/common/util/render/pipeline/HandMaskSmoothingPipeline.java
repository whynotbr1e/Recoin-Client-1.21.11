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

public final class HandMaskSmoothingPipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("recoin", "pipeline/hand_mask_smoothing");
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_hand_mask_smoothing");
    private static final int BUFFER_SIZE = 16;

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1F, 1F, 1F, 1F);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0F, 0F, 0F);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final BlendFunction REPLACE_BLEND = new BlendFunction(
            SourceFactor.ONE, DestFactor.ZERO,
            SourceFactor.ONE, DestFactor.ZERO
    );

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("HandMaskSmoothData", UniformType.UNIFORM_BUFFER)
                    .withSampler("CurrentSampler")
                    .withSampler("HistorySampler")
                    .withBlend(REPLACE_BLEND)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;

    private GpuTexture historyTextureA;
    private GpuTexture historyTextureB;
    private GpuTexture spatialTexture;
    private GpuTextureView historyViewA;
    private GpuTextureView historyViewB;
    private GpuTextureView spatialView;

    private int width;
    private int height;
    private boolean historyAIsCurrent = true;
    private boolean historyValid;
    private boolean initialized;

    private void ensureInitialized() {
        if (initialized) return;

        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        ByteBuffer dummyData = MemoryUtil.memAlloc(4);
        dummyData.putInt(0);
        dummyData.flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "recoin:hand_mask_smoothing_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummyData
        );
        MemoryUtil.memFree(dummyData);
        initialized = true;
    }

    private void ensureTextures(int targetWidth, int targetHeight, boolean spatial) {
        if (width != targetWidth || height != targetHeight) {
            cleanupTextures();
            width = targetWidth;
            height = targetHeight;
        }
        if (spatial ? spatialTexture != null : historyTextureA != null) return;
        int usage = GpuTexture.USAGE_COPY_DST
                | GpuTexture.USAGE_TEXTURE_BINDING
                | GpuTexture.USAGE_RENDER_ATTACHMENT;

        if (spatial) {
            spatialTexture = createTexture("recoin:hand_mask_spatial", targetWidth, targetHeight, usage);
            spatialView = RenderSystem.getDevice().createTextureView(spatialTexture);
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(spatialTexture, 0);
            return;
        }
        historyTextureA = createTexture("recoin:hand_mask_history_a", targetWidth, targetHeight, usage);
        historyTextureB = createTexture("recoin:hand_mask_history_b", targetWidth, targetHeight, usage);
        historyViewA = RenderSystem.getDevice().createTextureView(historyTextureA);
        historyViewB = RenderSystem.getDevice().createTextureView(historyTextureB);
        historyAIsCurrent = true;
        historyValid = false;
    }

    private GpuTexture createTexture(String label, int targetWidth, int targetHeight, int usage) {
        return RenderSystem.getDevice().createTexture(
                () -> label,
                usage,
                TextureFormat.RGBA8,
                targetWidth,
                targetHeight,
                1,
                1
        );
    }

    public GpuTextureView smoothSpatial(GpuTextureView source, int targetWidth, int targetHeight, float radiusPx) {
        if (source == null) return null;
        ensureInitialized();
        ensureTextures(targetWidth, targetHeight, true);
        render(source, source, spatialView, targetWidth, targetHeight, radiusPx, 0F);
        return spatialView;
    }

    public GpuTextureView smoothTemporal(GpuTextureView source, int targetWidth, int targetHeight,
                                         float radiusPx, float historyFade) {
        if (source == null) return null;
        ensureInitialized();
        ensureTextures(targetWidth, targetHeight, false);

        if (!historyValid) {
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.clearColorTexture(historyTextureA, 0);
            encoder.clearColorTexture(historyTextureB, 0);
        }

        GpuTextureView history = historyAIsCurrent ? historyViewA : historyViewB;
        GpuTextureView target = historyAIsCurrent ? historyViewB : historyViewA;
        render(source, history, target, targetWidth, targetHeight, radiusPx,
                historyValid ? historyFade : 0F);

        historyAIsCurrent = !historyAIsCurrent;
        historyValid = true;
        return target;
    }

    public void stopTemporalHistory() {
        historyValid = false;
    }

    private void render(GpuTextureView current, GpuTextureView history, GpuTextureView target,
                        int targetWidth, int targetHeight, float radiusPx, float historyFade) {
        prepareUniformData(targetWidth, targetHeight, radiusPx, historyFade);
        int size = dataBuffer.remaining();
        if (uniformBuffer == null || uniformBuffer.size() < size) {
            if (uniformBuffer != null) uniformBuffer.close();
            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:hand_mask_smoothing_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    size
            );
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(uniformBuffer.slice(), dataBuffer);
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "recoin:hand_mask_smoothing_pass",
                target,
                OptionalInt.empty())) {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            renderPass.bindTexture("CurrentSampler", current, linearSampler);
            renderPass.bindTexture("HistorySampler", history, linearSampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("HandMaskSmoothData", uniformBuffer);
            renderPass.draw(0, 6);
        }
    }

    private void prepareUniformData(int targetWidth, int targetHeight, float radiusPx, float historyFade) {
        dataBuffer.clear();
        dataBuffer.putFloat(targetWidth);
        dataBuffer.putFloat(targetHeight);
        dataBuffer.putFloat(Math.max(0.5F, radiusPx));
        dataBuffer.putFloat(Math.max(0F, Math.min(0.98F, historyFade)));
        dataBuffer.flip();
    }

    private void cleanupTextures() {
        if (historyViewA != null) historyViewA.close();
        if (historyViewB != null) historyViewB.close();
        if (spatialView != null) spatialView.close();
        if (historyTextureA != null) historyTextureA.close();
        if (historyTextureB != null) historyTextureB.close();
        if (spatialTexture != null) spatialTexture.close();

        historyViewA = null;
        historyViewB = null;
        spatialView = null;
        historyTextureA = null;
        historyTextureB = null;
        spatialTexture = null;
        width = 0;
        height = 0;
        historyValid = false;
    }

    public void close() {
        cleanupTextures();
        if (uniformBuffer != null) {
            uniformBuffer.close();
            uniformBuffer = null;
        }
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
