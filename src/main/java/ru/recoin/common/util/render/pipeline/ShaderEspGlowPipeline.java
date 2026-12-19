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
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;
import ru.recoin.implement.features.modules.render.ShaderESP;
import ru.recoin.implement.features.modules.render.ItemShader;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class ShaderEspGlowPipeline {
    private static final int MAX_RADIUS = 40;
    private static final int GLOW_DATA_SIZE = 64 + MAX_RADIUS * Float.BYTES;
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_shader_esp_glow");
    private static final RenderPipeline MODEL_SOURCE = sourcePipeline("source", null);
    private static final RenderPipeline MODEL_REDUCED_SOURCE = sourcePipeline("source_reduced", "DOWNSAMPLED_SOURCE");
    private static final RenderPipeline MODEL_STRIP = sourcePipeline("strip", "STRIP_GLOW_MODELS");
    private static final RenderPipeline MODEL_BLUR = bloomPipeline("blur", "HORIZONTAL", false);
    private static final RenderPipeline MODEL_BLUR_VERTICAL = bloomPipeline("blur_vertical", "VERTICAL", false);
    private static final RenderPipeline SPARSE_X = bloomPipeline("sparse_x", "HORIZONTAL", false, true);
    private static final RenderPipeline SPARSE_Y = bloomPipeline("sparse_y", "VERTICAL", false, true);
    private final MaskCoveragePipeline coverage = new MaskCoveragePipeline();
    private static final RenderPipeline MODEL_BLOOM = bloomPipeline("bloom", null, true);
    private static final RenderPipeline MODEL_SPARSE_BLOOM = bloomPipeline("sparse_bloom", null, true, true);
    private static final RenderPipeline MODEL_RESOLVED_BLOOM = bloomPipeline("bloom_resolved", "RESOLVED", true);
    private static final RenderPipeline ITEM_COMPOSITE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/item_shader"))
            .withVertexShader(SHADER)
            .withFragmentShader(Identifier.of("recoin", "core/item_shader"))
            .withShaderDefine("ITEM_COMPOSITE")
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("GlowData", UniformType.UNIFORM_BUFFER)
            .withSampler("MaskSampler").withSampler("GlowSampler")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build());
    private GpuBuffer vertex;
    private ByteBuffer data;
    private GpuTexture modelMask;
    private int sharedFrames;
    private GpuTextureView ownedMaskView;
    private GpuTextureView modelMaskView;
    private GpuTexture modelSource;
    private GpuTextureView modelSourceView;
    private GpuTexture modelBlur;
    private GpuTextureView modelBlurView;
    private boolean modelCaptured;
    private int blurDivisor;
    private final BlurKernel modelKernel = new BlurKernel();
    private final BlurKernel itemKernel = new BlurKernel();

    private static RenderPipeline sourcePipeline(String name, String define) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(Identifier.of("recoin", "pipeline/shader_esp_model_" + name))
                .withVertexShader(SHADER)
                .withFragmentShader(Identifier.of("recoin", "core/recoin_shader_esp_source"))
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .withSampler("MaskSampler")
                .withoutBlend()
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false).withCull(false);
        if (define != null) builder.withShaderDefine(define);
        if (!name.equals("strip")) builder.withUniform("GlowSourceData", UniformType.UNIFORM_BUFFER);
        return RenderPipelines.register(builder.build());
    }

    private static RenderPipeline bloomPipeline(String name, String define, boolean composite) {
        return bloomPipeline(name, define, composite, false);
    }

    private static RenderPipeline bloomPipeline(String name, String define, boolean composite, boolean sparse) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(Identifier.of("recoin", "pipeline/shader_esp_model_" + name))
                .withVertexShader(SHADER)
                .withFragmentShader(Identifier.of("recoin", "core/recoin_shader_esp_bloom"))
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .withUniform("GlowData", UniformType.UNIFORM_BUFFER)
                .withSampler("GlowSampler")
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false).withCull(false);
        if (define != null) builder.withShaderDefine(define);
        if (sparse) builder.withShaderDefine("SPARSE").withSampler("CoverageSampler");
        if (composite) builder.withSampler("MaskSampler").withBlend(BlendFunction.ADDITIVE);
        return RenderPipelines.register(builder.build());
    }

    public void beginFrame() {
        modelCaptured = false;
    }

    public void captureModels(Framebuffer outline, GpuTextureView sharedMask, int divisor) {
        modelCaptured = false;
        if (outline == null || outline.getColorAttachment() == null) return;
        int width = outline.textureWidth;
        int height = outline.textureHeight;
        if (width <= 0 || height <= 0) return;
        ensure();
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        // Glass marks opaque pixels. Glow reads only the 0.25/0.5 alpha markers, untouched by glass.
        if (sharedMask != null && !sharedMask.isClosed()
                && sharedMask.getWidth(0) == width && sharedMask.getHeight(0) == height) {
            if (ownedMaskView != null && ++sharedFrames >= 120) {
                ownedMaskView.close();
                modelMask.close();
                ownedMaskView = null;
                modelMask = null;
            }
            modelMaskView = sharedMask;
        } else {
            sharedFrames = 0;
            if (ownedMaskView == null || ownedMaskView.getWidth(0) != width || ownedMaskView.getHeight(0) != height) {
                releaseModelTextures();
                modelMask = RenderSystem.getDevice().createTexture(() -> "recoin:shader_esp_model_mask",
                        GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                        TextureFormat.RGBA8, width, height, 1, 1);
                ownedMaskView = RenderSystem.getDevice().createTextureView(modelMask);
            }
            encoder.copyTextureToTexture(outline.getColorAttachment(), modelMask, 0, 0, 0, 0, 0, width, height);
            modelMaskView = ownedMaskView;
        }
        if (blurDivisor != divisor || (modelSourceView != null
                && (modelSourceView.getWidth(0) != Math.ceilDiv(width, divisor)
                || modelSourceView.getHeight(0) != Math.ceilDiv(height, divisor)))) releaseBlurTextures();
        blurDivisor = divisor;
        drawModelSource(encoder, MODEL_STRIP, outline.getColorAttachmentView(), null);
        modelCaptured = true;
    }

    // The mask is immutable until composition. Build the glow source only if sampled.
    private void prepareGlowSource(CommandEncoder encoder, int width, int height, int color, boolean customColor, boolean items) {
        int divisor = blurDivisor;
        if (modelSourceView == null) {
            int blurWidth = Math.ceilDiv(width, divisor);
            int blurHeight = Math.ceilDiv(height, divisor);
            modelSource = RenderSystem.getDevice().createTexture(() -> "recoin:shader_esp_model_source",
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RGBA8, blurWidth, blurHeight, 1, 1);
            modelSourceView = RenderSystem.getDevice().createTextureView(modelSource);
            modelBlur = RenderSystem.getDevice().createTexture(() -> "recoin:shader_esp_model_blur",
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
                    TextureFormat.RGBA8, blurWidth, blurHeight, 1, 1);
            modelBlurView = RenderSystem.getDevice().createTextureView(modelBlur);
        }
        data.clear();
        data.putFloat(((color >> 16) & 0xFF) / 255.0F);
        data.putFloat(((color >> 8) & 0xFF) / 255.0F);
        data.putFloat((color & 0xFF) / 255.0F);
        data.putFloat(((color >>> 24) & 0xFF) / 255.0F);
        data.putFloat(customColor ? 1.0F : 0.0F).putFloat(divisor).putFloat(items ? 1 : 0).putFloat(0.0F).flip();
        drawModelSource(encoder, divisor == 1 ? MODEL_SOURCE : MODEL_REDUCED_SOURCE, modelSourceView, EffectUniforms.write(data));
    }

    private void drawModelSource(CommandEncoder encoder, RenderPipeline pipeline, GpuTextureView target, GpuBufferSlice sourceUniforms) {
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:shader_esp_model_source", target, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setVertexBuffer(0, vertex);
            pass.bindTexture("MaskSampler", modelMaskView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            if (sourceUniforms != null) pass.setUniform("GlowSourceData", sourceUniforms);
            pass.draw(0, 6);
        }
    }

    public void drawModels(Framebuffer main, ShaderESP shader, ItemShader items) {
        if (!modelCaptured || main == null || main.getColorAttachmentView() == null) return;
        modelCaptured = false;
        int width = main.textureWidth;
        int height = main.textureHeight;
        if (modelMaskView.isClosed() || modelMaskView.getWidth(0) != width || modelMaskView.getHeight(0) != height) return;
        if (shader != null && shader.isState()) drawLayer(main, shader, null);
        if (items != null && items.isState()) drawLayer(main, null, items);
    }

    private void drawLayer(Framebuffer main, ShaderESP shader, ItemShader items) {
        int width = main.textureWidth;
        int height = main.textureHeight;
        boolean itemPass = items != null;
        BlurKernel kernel = itemPass ? itemKernel : modelKernel;
        float intensity = itemPass ? items.intensity() : shader.getGlowIntensity();
        boolean blur = itemPass || intensity > 0;
        int color = itemPass ? items.color() : shader.getGlowColor();
        boolean custom = itemPass ? !items.rarity() : shader.isCustomColor();
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        if (blur) {
            prepareGlowSource(encoder, width, height, color, custom, itemPass);
            float radius = itemPass ? (items.mode() == 2 ? 14 : 20) : shader.getGlowRadius();
            kernel.update(radius, blurDivisor);
        }
        data.clear();
        data.putFloat(Math.ceilDiv(width, blurDivisor)).putFloat(Math.ceilDiv(height, blurDivisor))
                .putFloat(itemPass ? items.mode() : 0).putFloat(intensity);
        data.putFloat(itemPass ? items.opacity() : shader.getFillOpacity()).putFloat(kernel.centerWeight).putFloat(kernel.pairCount).putFloat(blurDivisor);
        if (itemPass) {
            float seconds = Math.floorMod(System.nanoTime(), 4096_000_000_000L) / 1e9F;
            data.putFloat(items.smokeSpeed()).putFloat(items.distortion()).putFloat(items.scanLines() ? 1 : 0).putFloat(seconds);
        } else {
            float phase = Math.floorMod(System.nanoTime(), 4_000_000_000L) / 4e9F;
            data.putFloat(shader.hasOutline() ? 1.0F : 0.0F).putFloat(shader.getBrightness())
                    .putFloat(shader.hasShimmer() ? 1.0F : 0.0F).putFloat(phase);
        }
        data.putFloat((color >> 16 & 255) / 255.0F).putFloat((color >> 8 & 255) / 255.0F)
                .putFloat((color & 255) / 255.0F).putFloat(custom ? (color >>> 24) / 255.0F : -1.0F);
        for (float tap : kernel.pairedTaps) data.putFloat(tap);
        data.flip();
        GpuBufferSlice uniforms = EffectUniforms.write(data);
        GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        boolean reduced = itemPass || blurDivisor != 1;
        GpuTextureView verticalCoverage = null;
        if (blur) {
            // The reduction pass is only worthwhile for wide kernels.
            boolean wide = kernel.pairCount >= 8;
            drawBlur(encoder, wide ? SPARSE_X : MODEL_BLUR, modelSourceView, modelBlurView, sampler, uniforms);
            if (reduced) drawBlur(encoder, wide ? SPARSE_Y : MODEL_BLUR_VERTICAL, modelBlurView, modelSourceView, sampler, uniforms);
            // Full resolution folds the vertical taps into the composite. Test the actual
            // horizontal output, so its halo counts even outside the original silhouette.
            else if (wide) verticalCoverage = coverage.drawRgb(modelBlurView);
        }
        try (RenderPass pass = encoder
                .createRenderPass(() -> "recoin:shader_esp_model_bloom", main.getColorAttachmentView(), OptionalInt.empty())) {
            RenderPipeline full = verticalCoverage != null ? MODEL_SPARSE_BLOOM : MODEL_BLOOM;
            pass.setPipeline(itemPass ? ITEM_COMPOSITE : reduced ? MODEL_RESOLVED_BLOOM : full);
            pass.setVertexBuffer(0, vertex);
            pass.bindTexture("MaskSampler", modelMaskView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.bindTexture("GlowSampler", blur ? (reduced ? modelSourceView : modelBlurView) : modelMaskView, sampler);
            if (verticalCoverage != null) {
                pass.bindTexture("CoverageSampler", verticalCoverage, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            }
            pass.setUniform("GlowData", uniforms);
            pass.draw(0, 6);
        }
    }

    private void drawBlur(CommandEncoder encoder, RenderPipeline pipeline, GpuTextureView from, GpuTextureView to,
                          GpuSampler sampler, GpuBufferSlice uniforms) {
        GpuTextureView tiles = pipeline == SPARSE_X || pipeline == SPARSE_Y ? coverage.drawRgb(from) : null;
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:shader_esp_blur", to, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setVertexBuffer(0, vertex);
            pass.bindTexture("GlowSampler", from, sampler);
            if (tiles != null) pass.bindTexture("CoverageSampler", tiles, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.setUniform("GlowData", uniforms);
            pass.draw(0, 6);
        }
    }

    // Model and item passes alternate with independent radii.
    private static final class BlurKernel {
        private final float[] pairedTaps = new float[MAX_RADIUS];
        private float cachedRadius = Float.NaN;
        private int cachedDivisor;
        private float centerWeight;
        private int pairCount;

        private void update(float radius, int divisor) {
            if (cachedRadius == radius && cachedDivisor == divisor) return;
            cachedRadius = radius;
            cachedDivisor = divisor;
            int taps = Math.clamp((int) Math.ceil(radius / divisor), 1, MAX_RADIUS);
            double sigma = Math.max(1.0, radius * 0.5) / divisor;
            double falloff = -0.5 / (sigma * sigma);
            double total = 1.0;
            pairCount = 0;
            for (int tap = 1; tap <= taps; tap += 2) {
                double first = Math.exp(falloff * tap * tap);
                double second = tap < taps ? Math.exp(falloff * (tap + 1) * (tap + 1)) : 0.0;
                double weight = first + second;
                pairedTaps[pairCount * 2] = (float) (tap + second / weight);
                pairedTaps[pairCount * 2 + 1] = (float) weight;
                total += 2.0 * weight;
                pairCount++;
            }
            centerWeight = (float) (1.0 / total);
            for (int pair = 0; pair < pairCount; pair++) pairedTaps[pair * 2 + 1] /= (float) total;
        }
    }

    private void releaseModelTextures() {
        if (ownedMaskView != null) ownedMaskView.close();
        ownedMaskView = null;
        if (modelMask != null) modelMask.close();
        modelMaskView = null;
        modelMask = null;
        modelCaptured = false;
        releaseBlurTextures();
    }

    private void releaseBlurTextures() {
        if (modelSourceView != null) modelSourceView.close();
        if (modelSource != null) modelSource.close();
        if (modelBlurView != null) modelBlurView.close();
        if (modelBlur != null) modelBlur.close();
        modelSourceView = null;
        modelSource = null;
        modelBlurView = null;
        modelBlur = null;
    }

    public void close() {
        coverage.close();
        releaseModelTextures();
        if (vertex != null) vertex.close();
        if (data != null) MemoryUtil.memFree(data);
        vertex = null;
        data = null;
    }

    private void ensure() {
        if (data != null) return;
        data = MemoryUtil.memAlloc(GLOW_DATA_SIZE);
        ByteBuffer dummy = MemoryUtil.memAlloc(4).putInt(0).flip();
        vertex = RenderSystem.getDevice().createBuffer(() -> "recoin:shader_esp_glow_vertex",
                GpuBuffer.USAGE_VERTEX, dummy);
        MemoryUtil.memFree(dummy);
    }
}
