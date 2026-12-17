package ru.recoin.compat.handglass.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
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
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public class KawaseBlurPipeline {

    // Only opaque masks can safely overwrite previously sampled levels under translucent blending.
    private final boolean opaqueMask;

    public KawaseBlurPipeline() { this(false); }

    public KawaseBlurPipeline(boolean opaqueMask) { this.opaqueMask = opaqueMask; }

    private static final RenderPipeline DOWN_PIPELINE = createPipeline("kawase_down", "kawase_down");
    private static final RenderPipeline ITEM_DOWN_PIPELINE = createPipeline("kawase_down", "kawase_down", true);
    private static final RenderPipeline UP_PIPELINE = createPipeline("kawase_up", "kawase_up");
    private static final RenderPipeline OUTLINE_DOWN_PIPELINE = createPipeline("kawase_down", "glass_outline_down");
    private static final RenderPipeline OUTLINE_UP_PIPELINE = createPipeline("kawase_up", "glass_outline_up");

    private static final RenderPipeline HUD_DOWN_PIPELINE = createPipeline("kawase_down", "light_kawase_down");
    private static final RenderPipeline HUD_UP_PIPELINE = createPipeline("kawase_up", "light_kawase_up");

    private static RenderPipeline createPipeline(String vertexShader, String fragmentShader) {
        return createPipeline(vertexShader, fragmentShader, false);
    }

    private static RenderPipeline createPipeline(String vertexShader, String fragmentShader, boolean itemGlow) {
        var builder = RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET);
        if (itemGlow) builder.withShaderDefine("ITEM_GLOW");
        return RenderPipelines.register(builder
                .withLocation(Identifier.of("recoin", "pipeline/" + fragmentShader + (itemGlow ? "_item" : "")))
                .withVertexShader(Identifier.of("recoin", "core/" + vertexShader))
                .withFragmentShader(Identifier.of("recoin", "core/" + fragmentShader))
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .withUniform("KawaseData", UniformType.UNIFORM_BUFFER)
                .withSampler("Sampler0")
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .build());
    }

    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f(0, 0, 0);
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private static final int MAX_ITERATIONS = 8;
    private static final int BUFFER_SIZE = 32;

    private final GpuBuffer[] passUniforms = new GpuBuffer[MAX_ITERATIONS * 2 + 1];
    private final int[] uniformWidths = new int[MAX_ITERATIONS * 2 + 1];
    private final int[] uniformHeights = new int[MAX_ITERATIONS * 2 + 1];
    private final float[] uniformOffsets = new float[MAX_ITERATIONS * 2 + 1];
    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;

    private final GpuTexture[] downTextures = new GpuTexture[MAX_ITERATIONS];
    private final GpuTextureView[] downTextureViews = new GpuTextureView[MAX_ITERATIONS];
    private final GpuTexture[] upTextures = new GpuTexture[MAX_ITERATIONS];
    private final GpuTextureView[] upTextureViews = new GpuTextureView[MAX_ITERATIONS];

    private final int[] levelWidths = new int[MAX_ITERATIONS];
    private final int[] levelHeights = new int[MAX_ITERATIONS];

    private GpuTexture finalTexture;
    private GpuTextureView finalTextureView;

    private int lastWidth = 0;
    private int lastHeight = 0;
    private void ensureInitialized() {
        if (dataBuffer != null) return;

        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "minecraft:kawase_dummy_vertex", GpuBuffer.USAGE_VERTEX,
                    stack.malloc(4).putInt(0).flip());
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    private void ensureFramebuffers(int width, int height, int iterations, boolean halfResolution) {
        if (width != lastWidth || height != lastHeight) {
            cleanupFramebuffers();
            lastWidth = width;
            lastHeight = height;
        }

        int levelWidth = width;
        int levelHeight = height;
        for (int i = 0; i < iterations; i++) {
            levelWidth = Math.max(1, levelWidth / 2);
            levelHeight = Math.max(1, levelHeight / 2);
            if (downTextures[i] == null) {
                levelWidths[i] = levelWidth;
                levelHeights[i] = levelHeight;
                downTextures[i] = createTarget("kawase_down_" + i, levelWidth, levelHeight);
                downTextureViews[i] = RenderSystem.getDevice().createTextureView(downTextures[i]);
            }
            if (!halfResolution && (!opaqueMask || i == iterations - 1) && upTextures[i] == null) {
                upTextures[i] = createTarget("kawase_up_" + i, levelWidth, levelHeight);
                upTextureViews[i] = RenderSystem.getDevice().createTextureView(upTextures[i]);
            }
        }
        if (!halfResolution && finalTexture == null) {
            finalTexture = createTarget("kawase_final", width, height);
            finalTextureView = RenderSystem.getDevice().createTextureView(finalTexture);
        }
    }

    private static GpuTexture createTarget(String label, int width, int height) {
        return RenderSystem.getDevice().createTexture(
                () -> "minecraft:" + label,
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                TextureFormat.RGBA8, width, height, 1, 1);
    }

    private void cleanupFramebuffers() {
        if (finalTextureView != null) {
            finalTextureView.close();
            finalTextureView = null;
        }
        if (finalTexture != null) {
            finalTexture.close();
            finalTexture = null;
        }

        for (int i = 0; i < MAX_ITERATIONS; i++) {
            if (downTextureViews[i] != null) {
                downTextureViews[i].close();
                downTextureViews[i] = null;
            }
            if (downTextures[i] != null) {
                downTextures[i].close();
                downTextures[i] = null;
            }
            if (upTextureViews[i] != null) {
                upTextureViews[i].close();
                upTextureViews[i] = null;
            }
            if (upTextures[i] != null) {
                upTextures[i].close();
                upTextures[i] = null;
            }
        }
    }

    public GpuTextureView blur(GpuTexture sourceTexture, GpuTextureView sourceView, int width, int height, int iterations, float offset) {
        return blur(sourceTexture, sourceView, width, height, iterations, offset, DOWN_PIPELINE, UP_PIPELINE, false);
    }

    public GpuTextureView blurItemGlow(GpuTexture source, GpuTextureView view, int width, int height, int iterations, float offset) {
        return blur(source, view, width, height, iterations, offset, ITEM_DOWN_PIPELINE, UP_PIPELINE, false);
    }

    public GpuTextureView blurOutline(GpuTexture sourceTexture, GpuTextureView sourceView,
                                      int width, int height, float offset) {
        return blur(sourceTexture, sourceView, width, height, 3, offset, OUTLINE_DOWN_PIPELINE, OUTLINE_UP_PIPELINE, true);
    }

    public GpuTextureView blurHud(GpuTexture sourceTexture, GpuTextureView sourceView, int width, int height, float offset) {
        return blur(sourceTexture, sourceView, width, height, 2, offset, HUD_DOWN_PIPELINE, HUD_UP_PIPELINE, true);
    }

    private GpuTextureView blur(GpuTexture sourceTexture, GpuTextureView sourceView,
                                int width, int height, int iterations, float offset,
                                RenderPipeline downPipeline, RenderPipeline upPipeline, boolean halfResolution) {
        if (sourceTexture == null || sourceView == null) return null;

        ensureInitialized();
        iterations = Math.clamp(iterations, 1, MAX_ITERATIONS);
        try {
            ensureFramebuffers(width, height, iterations, halfResolution);
        } catch (RuntimeException | Error failure) {
            cleanupFramebuffers();
            throw failure;
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        GpuTextureView currentSource = sourceView;
        int currentWidth = width;
        int currentHeight = height;

        for (int i = 0; i < iterations; i++) {
            int targetWidth = levelWidths[i];
            int targetHeight = levelHeights[i];

            GpuBuffer uniformBuffer = uniformForPass(encoder, i, currentWidth, currentHeight, offset);

            int finalI = i;
            try (RenderPass renderPass = encoder.createRenderPass(
                    () -> "minecraft:kawase_down_pass_" + finalI,
                    downTextureViews[i],
                    OptionalInt.empty())) {

                renderPass.setPipeline(downPipeline);
                renderPass.setVertexBuffer(0, dummyVertexBuffer);
                renderPass.bindTexture("Sampler0", currentSource, sampler);

                RenderSystem.bindDefaultUniforms(renderPass);
                renderPass.setUniform("DynamicTransforms", dynamicTransforms);
                renderPass.setUniform("KawaseData", uniformBuffer);

                renderPass.draw(0, 6);
            }

            currentSource = downTextureViews[i];
            currentWidth = targetWidth;
            currentHeight = targetHeight;
        }

        int firstUpsample = halfResolution ? iterations - 2 : iterations - 1;
        for (int i = firstUpsample; i >= 0; i--) {
            GpuBuffer uniformBuffer = uniformForPass(encoder, MAX_ITERATIONS + i, currentWidth, currentHeight, offset);

            GpuTextureView target = (halfResolution || (opaqueMask && i < firstUpsample)) ? downTextureViews[i] : upTextureViews[i];
            int finalI = i;
            try (RenderPass renderPass = encoder.createRenderPass(
                    () -> "minecraft:kawase_up_pass_" + finalI,
                    target,
                    OptionalInt.empty())) {

                renderPass.setPipeline(upPipeline);
                renderPass.setVertexBuffer(0, dummyVertexBuffer);
                renderPass.bindTexture("Sampler0", currentSource, sampler);

                RenderSystem.bindDefaultUniforms(renderPass);
                renderPass.setUniform("DynamicTransforms", dynamicTransforms);
                renderPass.setUniform("KawaseData", uniformBuffer);

                renderPass.draw(0, 6);
            }

            currentSource = target;
            currentWidth = levelWidths[i];
            currentHeight = levelHeights[i];
        }

        if (halfResolution) return currentSource;

        GpuBuffer uniformBuffer = uniformForPass(encoder, MAX_ITERATIONS * 2, currentWidth, currentHeight, offset);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "minecraft:kawase_final_pass",
                finalTextureView,
                OptionalInt.empty())) {

            renderPass.setPipeline(upPipeline);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            renderPass.bindTexture("Sampler0", currentSource, sampler);

            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("KawaseData", uniformBuffer);

            renderPass.draw(0, 6);
        }

        return finalTextureView;
    }

    private GpuBuffer uniformForPass(CommandEncoder encoder, int index, int width, int height, float offset) {
        GpuBuffer buffer = passUniforms[index];
        if (buffer != null && uniformWidths[index] == width && uniformHeights[index] == height
                && uniformOffsets[index] == offset) return buffer;
        if (buffer == null) {
            buffer = RenderSystem.getDevice().createBuffer(() -> "minecraft:kawase_uniform_" + index,
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
            passUniforms[index] = buffer;
        }
        prepareUniformData(width, height, offset);
        encoder.writeToBuffer(buffer.slice(), dataBuffer);
        uniformWidths[index] = width;
        uniformHeights[index] = height;
        uniformOffsets[index] = offset;
        return buffer;
    }

    private void prepareUniformData(int width, int height, float offset) {
        dataBuffer.clear();
        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);
        dataBuffer.putFloat(offset);
        dataBuffer.putFloat(0);
        dataBuffer.flip();
    }

    public void close() {
        cleanupFramebuffers();

        for (int i = 0; i < passUniforms.length; i++) {
            if (passUniforms[i] != null) {
                passUniforms[i].close();
                passUniforms[i] = null;
            }
        }
        if (dummyVertexBuffer != null) {
            dummyVertexBuffer.close();
            dummyVertexBuffer = null;
        }
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
        }
    }
}
