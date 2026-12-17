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
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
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
import ru.recoin.core.Main;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class DirectBlurPipeline {
    private static final Identifier PIPELINE_ID = Identifier.of("recoin", "pipeline/direct_blur");
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_direct_blur");
    private static final int BUFFER_SIZE = 128;
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1F, 1F, 1F, 1F);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("BlurData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final RenderPipeline PREPASS_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/direct_blur_prepass"))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withShaderDefine("BLUR_PREPASS")
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("BlurData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withoutBlend()
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private GpuBuffer dummyVertexBuffer;
    private ByteBuffer dataBuffer;
    private GpuTexture copyTexture;
    private GpuTextureView copyTextureView;
    private GpuTexture prepassTexture;
    private GpuTextureView prepassTextureView;
    private int lastWidth;
    private int lastHeight;
    private final int[] scissorBounds = new int[4];
    private boolean scissorActive;

    private static final long MAX_SNAPSHOT_AGE_NS = 5_000_000L;
    private boolean frameSnapshotValid;
    private boolean reusablePrepass;
    private int preparedLeft, preparedBottom, preparedRight, preparedTop;
    private float preparedX, preparedY, preparedWidth, preparedHeight, preparedRadius;
    private long lastSnapshotNanos;
    private float lastScreenWidth = -1.0F;
    private float lastScreenHeight = -1.0F;
    private float lastGuiScale = -1.0F;
    private boolean liveMode;

    public void beginFrame() {
        frameSnapshotValid = false;
    }

    public void setLiveMode(boolean liveMode) {
        this.liveMode = liveMode;
    }

    public void drawBlur(float x, float y, float width, float height, float radius, float[] radii, int color) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getFramebuffer() == null || client.getFramebuffer().getColorAttachment() == null) {
            return;
        }

        if (!updateVisibleScissor(x, y, width, height)) return;

        ensureInitialized();

        int fbWidth = client.getFramebuffer().textureWidth;
        int fbHeight = client.getFramebuffer().textureHeight;
        boolean recreated = ensureTextures(fbWidth, fbHeight);

        float screenWidth = client.getWindow().getScaledWidth();
        float screenHeight = client.getWindow().getScaledHeight();
        float guiScale = getGuiScale(client);

        if (screenWidth != lastScreenWidth || screenHeight != lastScreenHeight || guiScale != lastGuiScale) {
            frameSnapshotValid = false;
            lastScreenWidth = screenWidth;
            lastScreenHeight = screenHeight;
            lastGuiScale = guiScale;
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        long now = System.nanoTime();
        if (liveMode || recreated || !frameSnapshotValid || (now - lastSnapshotNanos) >= MAX_SNAPSHOT_AGE_NS) {
            encoder.copyTextureToTexture(ru.recoin.common.util.render.HudLayer.source(client.getFramebuffer()).getColorAttachment(), copyTexture,
                    0, 0, 0, 0, 0, fbWidth, fbHeight);
            reusablePrepass = false;
            frameSnapshotValid = true;
            lastSnapshotNanos = now;
        }

        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);

        // The horizontal shader ignores tint and corner radii. Keep every composite in order.
        int samples = Math.max(1, Math.min(10, (int) Math.ceil(radius)));
        int left = 0, bottom = 0, right = fbWidth, top = fbHeight;
        if (scissorActive) {
            int scale = (int) client.getWindow().getScaleFactor();
            int pad = samples + 3;
            left = Math.max(0, scissorBounds[0] * scale - pad);
            bottom = Math.max(0, client.getWindow().getHeight() - (scissorBounds[1] + scissorBounds[3]) * scale - pad);
            right = Math.min(fbWidth, (scissorBounds[0] + scissorBounds[2]) * scale + pad);
            top = Math.min(fbHeight, client.getWindow().getHeight() - scissorBounds[1] * scale + pad);
        }
        // The second pass only moves along Y. Its X footprint is the quad plus
        // the one-pixel vertex expansion, linear filtering and rounding.
        if (client.getWindow().getFramebufferWidth() == fbWidth) {
            left = Math.max(left, (int) Math.floor(x * guiScale - 3.0F));
            right = Math.min(right, (int) Math.ceil((x + width) * guiScale + 3.0F));
            if (right <= left) return;
        }
        if (!reusablePrepass || preparedLeft != left || preparedBottom != bottom
                || preparedRight != right || preparedTop != top || preparedX != x || preparedY != y
                || preparedWidth != width || preparedHeight != height || preparedRadius != radius) {
            reusablePrepass = false;
            float margin = (samples + 3) / Math.max(guiScale, 0.001F);
            prepareUniformData(x - margin, y - margin, width + margin * 2.0F, height + margin * 2.0F,
                    screenWidth, screenHeight, fbWidth, fbHeight, guiScale, radius, radii, color);
            GpuBufferSlice prepassUniform = EffectUniforms.write(dataBuffer);

            try (RenderPass renderPass = encoder.createRenderPass(
                    () -> "recoin:direct_blur_prepass",
                    prepassTextureView,
                    OptionalInt.empty())) {
                renderPass.setPipeline(PREPASS_PIPELINE);
                renderPass.setVertexBuffer(0, dummyVertexBuffer);
                renderPass.bindTexture("Sampler0", copyTextureView, sampler);
                RenderSystem.bindDefaultUniforms(renderPass);
                renderPass.setUniform("DynamicTransforms", dynamicTransforms);
                renderPass.setUniform("BlurData", prepassUniform);
                if (scissorActive || left > 0 || right < fbWidth) {
                    renderPass.enableScissor(left, bottom, Math.max(0, right - left), Math.max(0, top - bottom));
                }
                renderPass.draw(0, 6);
            }
            preparedX = x;
            preparedY = y;
            preparedWidth = width;
            preparedHeight = height;
            preparedRadius = radius;
            preparedLeft = left;
            preparedBottom = bottom;
            preparedRight = right;
            preparedTop = top;
            reusablePrepass = true;
        }

        prepareUniformData(x, y, width, height, screenWidth, screenHeight, fbWidth, fbHeight,
                guiScale, radius, radii, color);
        GpuBufferSlice blurUniform = EffectUniforms.write(dataBuffer);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "recoin:direct_blur_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {
            renderPass.setPipeline(PIPELINE);
            renderPass.setVertexBuffer(0, dummyVertexBuffer);
            renderPass.bindTexture("Sampler0", prepassTextureView, sampler);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform("DynamicTransforms", dynamicTransforms);
            renderPass.setUniform("BlurData", blurUniform);
            if (scissorActive) {
                int scale = (int) client.getWindow().getScaleFactor();
                renderPass.enableScissor(
                        scissorBounds[0] * scale,
                        client.getWindow().getHeight() - (scissorBounds[1] + scissorBounds[3]) * scale,
                        scissorBounds[2] * scale,
                        scissorBounds[3] * scale
                );
            }
            renderPass.draw(0, 6);
        }
    }

    private boolean updateVisibleScissor(float x, float y, float width, float height) {
        scissorActive = false;
        Main main = Main.getInstance();
        if (main == null || main.getScissorManager() == null) return true;

        if (!main.getScissorManager().copyCurrentBounds(scissorBounds)) return true;

        int left = (int) Math.floor(x);
        int top = (int) Math.floor(y);
        int right = (int) Math.ceil(x + width);
        int bottom = (int) Math.ceil(y + height);
        int clippedLeft = Math.max(left, scissorBounds[0]);
        int clippedTop = Math.max(top, scissorBounds[1]);
        int clippedRight = Math.min(right, scissorBounds[0] + scissorBounds[2]);
        int clippedBottom = Math.min(bottom, scissorBounds[1] + scissorBounds[3]);

        if (clippedRight <= clippedLeft || clippedBottom <= clippedTop) return false;

        scissorBounds[0] = clippedLeft;
        scissorBounds[1] = clippedTop;
        scissorBounds[2] = clippedRight - clippedLeft;
        scissorBounds[3] = clippedBottom - clippedTop;
        scissorActive = true;
        return true;
    }

    private void ensureInitialized() {
        if (dataBuffer != null) return;

        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:direct_blur_dummy_vertex", GpuBuffer.USAGE_VERTEX,
                    stack.malloc(4).putInt(0).flip());
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    private boolean ensureTextures(int width, int height) {
        if (prepassTextureView != null && lastWidth == width && lastHeight == height) {
            return false;
        }
        releaseTextures();
        try {
            createTextures(width, height);
        } catch (RuntimeException | Error failure) {
            releaseTextures();
            throw failure;
        }
        return true;
    }

    public void close() {
        releaseTextures();
        if (dummyVertexBuffer != null) {
            dummyVertexBuffer.close();
            dummyVertexBuffer = null;
        }
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
        }
        beginFrame();
    }

    private void releaseTextures() {
        if (copyTextureView != null) {
            copyTextureView.close();
            copyTextureView = null;
        }
        if (copyTexture != null) {
            copyTexture.close();
            copyTexture = null;
        }
        if (prepassTextureView != null) {
            prepassTextureView.close();
            prepassTextureView = null;
        }
        if (prepassTexture != null) {
            prepassTexture.close();
            prepassTexture = null;
        }
    }

    private void createTextures(int width, int height) {
        copyTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:direct_blur_copy",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8,
                width, height, 1, 1
        );
        copyTextureView = RenderSystem.getDevice().createTextureView(copyTexture);
        prepassTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:direct_blur_prepass",
                GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8,
                width, height, 1, 1
        );
        prepassTextureView = RenderSystem.getDevice().createTextureView(prepassTexture);
        lastWidth = width;
        lastHeight = height;
    }

    private void prepareUniformData(float x, float y, float width, float height,
                                    float screenWidth, float screenHeight,
                                    int fbWidth, int fbHeight, float guiScale,
                                    float blurRadius, float[] radii, int color) {
        dataBuffer.clear();
        dataBuffer.putFloat(x);
        dataBuffer.putFloat(y);
        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);
        dataBuffer.putFloat(screenWidth);
        dataBuffer.putFloat(screenHeight);
        dataBuffer.putFloat(guiScale);
        dataBuffer.putFloat(blurRadius);
        dataBuffer.putFloat(fbWidth);
        dataBuffer.putFloat(fbHeight);
        dataBuffer.putFloat(0);
        dataBuffer.putFloat(0);
        dataBuffer.putFloat(radii[0]);
        dataBuffer.putFloat(radii[1]);
        dataBuffer.putFloat(radii[2]);
        dataBuffer.putFloat(radii[3]);
        dataBuffer.putFloat(((color >> 16) & 0xFF) / 255.0F);
        dataBuffer.putFloat(((color >> 8) & 0xFF) / 255.0F);
        dataBuffer.putFloat((color & 0xFF) / 255.0F);
        dataBuffer.putFloat(((color >> 24) & 0xFF) / 255.0F);
        dataBuffer.flip();
    }

    private float getGuiScale(MinecraftClient client) {
        int scaledWidth = Math.max(1, client.getWindow().getScaledWidth());
        return (float) client.getWindow().getFramebufferWidth() / (float) scaledWidth;
    }
}
