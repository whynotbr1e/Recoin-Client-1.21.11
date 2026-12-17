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

public final class PlayerGlassPipeline {
    public static final int MARKER_COLOR = 0xFF03FB07;
    private static final Identifier VERTEX = Identifier.of("recoin", "core/recoin_player_glass");
    private static final BlendFunction REPLACE = new BlendFunction(
            SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO);
    private static final RenderPipeline GLASS = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/player_glass"))
                    .withVertexShader(VERTEX)
                    .withFragmentShader(Identifier.of("recoin", "core/recoin_player_glass"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("GlassData", UniformType.UNIFORM_BUFFER)
                    .withSampler("MaskSampler")
                    .withSampler("SceneSampler")
                    .withSampler("SceneDepthSampler")
                    .withSampler("MainDepthSampler")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());
    private static final RenderPipeline HAND = effectPipeline("hand", "recoin_hand_effect", "HandEffectData");
    private static final RenderPipeline SKY = effectPipeline("sky", "recoin_custom_sky", "SkyData");
    private static final RenderPipeline STARDUST = effectPipeline("stardust", "stardust_sky", "StardustSky");
    private static final RenderPipeline NEBULA = effectPipeline("nebula", "nebula_sky", "SkyShaderData");
    private static final RenderPipeline STRIP = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/player_glass_strip"))
                    .withVertexShader(VERTEX)
                    .withFragmentShader(Identifier.of("recoin", "core/recoin_player_glass_strip"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withSampler("MaskSampler")
                    .withBlend(REPLACE)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());
    private static final Vector4f MODULATOR = new Vector4f(1, 1, 1, 1);
    private static final Vector3f OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE = new Matrix4f();
    private static final PlayerGlassPipeline INSTANCE = new PlayerGlassPipeline();

    private GpuBuffer uniform;
    private GpuBuffer effectUniform;
    private GpuBuffer vertex;
    private ByteBuffer data;
    private ByteBuffer effectData;
    private GpuTexture sceneColor;
    private GpuTextureView sceneColorView;
    private GpuTexture sceneDepth;
    private GpuTextureView sceneDepthView;
    private GpuTexture maskCopy;
    private GpuTextureView maskCopyView;
    private long maskVersion;

    public long maskVersion() {
        return maskVersion;
    }

    /** Only lend a snapshot produced by the immediately preceding draw, never a deferred overlay. */
    public GpuTextureView maskSince(long previousVersion) {
        return previousVersion != maskVersion ? maskCopyView : null;
    }
    private int width;
    private int height;
    private boolean captured;
    private boolean capturedColor;

    private PlayerGlassPipeline() {
    }

    public static PlayerGlassPipeline getInstance() {
        return INSTANCE;
    }

    public static PlayerGlassPipeline createPreviewPipeline() {
        return new PlayerGlassPipeline();
    }

    private static RenderPipeline effectPipeline(String name, String fragment, String block) {
        var builder = RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withLocation(Identifier.of("recoin", "pipeline/player_glass_" + name))
                .withVertexShader(VERTEX).withFragmentShader(Identifier.of("recoin", "core/" + fragment))
                .withShaderDefine("PLAYER_GLASS")
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .withUniform("GlassData", UniformType.UNIFORM_BUFFER).withUniform(block, UniformType.UNIFORM_BUFFER)
                .withSampler("MaskSampler")
                .withSampler("SceneDepthSampler").withSampler("MainDepthSampler")
                .withBlend(BlendFunction.TRANSLUCENT).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false).withCull(false);
        if (name.equals("hand")) builder.withSampler("SceneSampler");
        return RenderPipelines.register(builder.build());
    }

    public void capture(Framebuffer main, String shader) {
        captured = false;
        if (main == null || main.getColorAttachment() == null || main.getDepthAttachment() == null) return;
        ensure(main.textureWidth, main.textureHeight);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        capturedColor = shader.equals("Стекло") || handMode(shader) >= 0;
        if (capturedColor) {
            if (sceneColor == null) {
                sceneColor = RenderSystem.getDevice().createTexture(() -> "recoin:player_glass_scene",
                        GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                        main.getColorAttachment().getFormat(), width, height, 1, 1);
                sceneColorView = RenderSystem.getDevice().createTextureView(sceneColor);
            }
            encoder.copyTextureToTexture(main.getColorAttachment(), sceneColor, 0, 0, 0, 0, 0, width, height);
        }
        encoder.copyTextureToTexture(main.getDepthAttachment(), sceneDepth, 0, 0, 0, 0, 0, width, height);
        captured = true;
    }

    public void draw(Framebuffer main, Framebuffer outline, int tint, float tintAmount, float refraction,
                     float blur, float rim, float chroma, float wave, float opacity,
                     String shader, float speed, float brightness) {
        if (!captured || main == null || outline == null || outline.getColorAttachment() == null
                || main.textureWidth != width || main.textureHeight != height
                || outline.textureWidth != width || outline.textureHeight != height) return;
        captured = false;
        int handMode = handMode(shader);
        RenderPipeline pipeline = shader.equals("Стекло") ? GLASS : handMode >= 0 ? HAND
                : shader.equals("Aurora") || shader.equals("Stardust") ? STARDUST
                : shader.equals("Nebula") ? NEBULA : SKY;
        boolean readsColor = pipeline == GLASS || pipeline == HAND;
        if (readsColor && !capturedColor) return;
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(outline.getColorAttachment(), maskCopy, 0, 0, 0, 0, 0, width, height);
        maskVersion++;

        data.clear();
        float time = (System.nanoTime() % 600_000_000_000L) / 1.0E9F;
        data.putFloat(width).putFloat(height).putFloat(refraction).putFloat(time);
        data.putFloat(((tint >> 16) & 0xFF) / 255.0F).putFloat(((tint >> 8) & 0xFF) / 255.0F)
                .putFloat((tint & 0xFF) / 255.0F).putFloat(tintAmount);
        data.putFloat(blur).putFloat(rim).putFloat(chroma).putFloat(opacity);
        data.putFloat(wave).putFloat(brightness).putFloat(0.0F).putFloat(0.0F).flip();
        encoder.writeToBuffer(uniform.slice(), data);
        String block = pipeline == HAND ? "HandEffectData" : pipeline == STARDUST ? "StardustSky"
                : pipeline == NEBULA ? "SkyShaderData" : "SkyData";
        if (pipeline != GLASS) {
            updateEffectData(pipeline, shader, handMode, tint, time * speed);
            encoder.writeToBuffer(effectUniform.slice(), effectData);
        }

        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), MODULATOR, OFFSET, TEXTURE);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:player_glass",
                main.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setVertexBuffer(0, vertex);
            pass.bindTexture("MaskSampler", maskCopyView, nearest);
            if (readsColor) pass.bindTexture("SceneSampler", sceneColorView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.bindTexture("SceneDepthSampler", sceneDepthView, nearest);
            pass.bindTexture("MainDepthSampler", main.getDepthAttachmentView(), nearest);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("GlassData", uniform);
            if (pipeline != GLASS) pass.setUniform(block, effectUniform);
            pass.draw(0, 6);
        }
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:player_glass_strip",
                outline.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(STRIP);
            pass.setVertexBuffer(0, vertex);
            pass.bindTexture("MaskSampler", maskCopyView, nearest);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.draw(0, 6);
        }
    }

    private static int handMode(String shader) {
        return switch (shader) {
            case "Аура" -> 16;
            case "Огонь" -> 19;
            case "Туманность" -> 12;
            case "Плазма" -> 18;
            case "Черная дыра" -> 15;
            case "Галактика" -> 20;
            case "Лава" -> 21;
            case "Электро" -> 23;
            case "Матрица" -> 25;
            case "Свечение 2" -> 26;
            default -> -1;
        };
    }

    private void updateEffectData(RenderPipeline pipeline, String shader, int mode, int color, float time) {
        effectData.clear();
        for (int i = 0; i < 40; i++) effectData.putFloat(0.0F);
        effectData.clear();
        int secondary = 0xFF000000 | ((color & 0x00FEFEFE) >>> 1);
        if (pipeline == HAND) {
            vector(width, height, time, mode);
            color(color);
            color(secondary);
            vector(1.3F, 0.04F, 5.0F, 1.0F);
        } else if (pipeline == STARDUST) {
            color(color);
            color(secondary);
            vector(0.0F, 0.3F, 1.0F, 0.0F);
            vector(width, height, time, 14000.0F / 24000.0F);
            vector(1.15F, 1880.0F / 3600.0F, 0.0F, 0.0F);
            for (int i = 0; i < 16; i++) effectData.putFloat(i % 5 == 0 ? 1.0F : 0.0F);
            effectData.putInt(shader.equals("Stardust") ? 1 : 0).putInt(0).putInt(0).putInt(0);
        } else if (pipeline == NEBULA) {
            vector(width, height, time, 1.0F);
            vector(1.15F, 0.92F, 70.0F, 0.0F);
            vector(0.0F, 0.0F, 0.0F, 1.0F);
            color(0xFF10172F);
            color(0xFF595B83);
            color(color);
            color(secondary);
            color(0xFFFFF0CB);
            color(0xFF8998BB);
            vector(0.0F, 1.0F, 0.0F, 0.0F);
        } else {
            int skyMode = switch (shader) {
                case "Deep Space" -> 3;
                case "Summer" -> 7;
                case "Horizon" -> 9;
                case "Synthwave" -> 11;
                case "Gas Giant" -> 12;
                case "Rift" -> 13;
                case "Blood Moon" -> 14;
                case "Crimson" -> 15;
                case "Cosmic" -> 16;
                default -> 0;
            };
            vector(width, height, time, skyMode);
            vector(0.0F, 0.0F, 0.0F, 0.0F);
            vector(0.0F, 0.0F, 0.0F, 0.0F);
            color(color);
            vector(1.0F, 0.0F, 0.0F, 0.0F);
            vector(0.0F, 0.0F, 0.0F, 0.0F);
        }
        effectData.position(160).flip();
    }

    private void vector(float x, float y, float z, float w) {
        effectData.putFloat(x).putFloat(y).putFloat(z).putFloat(w);
    }

    private void color(int color) {
        vector((color >>> 16 & 255) / 255.0F, (color >>> 8 & 255) / 255.0F, (color & 255) / 255.0F, 1.0F);
    }

    public void close() {
        releaseTextures();
        if (uniform != null) uniform.close();
        if (effectUniform != null) effectUniform.close();
        if (vertex != null) vertex.close();
        if (data != null) MemoryUtil.memFree(data);
        if (effectData != null) MemoryUtil.memFree(effectData);
        uniform = null;
        effectUniform = null;
        vertex = null;
        data = null;
        effectData = null;
        captured = false;
    }

    private void ensure(int w, int h) {
        if (data == null) {
            data = MemoryUtil.memAlloc(64);
            uniform = RenderSystem.getDevice().createBuffer(() -> "recoin:player_glass_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 64);
            effectData = MemoryUtil.memAlloc(160);
            effectUniform = RenderSystem.getDevice().createBuffer(() -> "recoin:player_effect_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 160);
            ByteBuffer dummy = MemoryUtil.memAlloc(4).putInt(0).flip();
            vertex = RenderSystem.getDevice().createBuffer(() -> "recoin:player_glass_vertex",
                    GpuBuffer.USAGE_VERTEX, dummy);
            MemoryUtil.memFree(dummy);
        }
        if (sceneDepth != null && w == width && h == height) return;
        releaseTextures();
        int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
        sceneDepth = RenderSystem.getDevice().createTexture(() -> "recoin:player_glass_depth",
                usage, TextureFormat.DEPTH32, w, h, 1, 1);
        sceneDepthView = RenderSystem.getDevice().createTextureView(sceneDepth);
        maskCopy = RenderSystem.getDevice().createTexture(() -> "recoin:player_glass_mask",
                usage, TextureFormat.RGBA8, w, h, 1, 1);
        maskCopyView = RenderSystem.getDevice().createTextureView(maskCopy);
        width = w;
        height = h;
    }

    private void releaseTextures() {
        if (sceneColorView != null) sceneColorView.close();
        if (sceneColor != null) sceneColor.close();
        if (sceneDepthView != null) sceneDepthView.close();
        if (sceneDepth != null) sceneDepth.close();
        if (maskCopyView != null) maskCopyView.close();
        if (maskCopy != null) maskCopy.close();
        sceneColorView = null;
        sceneColor = null;
        sceneDepthView = null;
        sceneDepth = null;
        maskCopyView = null;
        maskCopy = null;
        width = 0;
        height = 0;
    }
}
