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
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render2DUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class DropShadowPipeline {
    public static final DropShadowPipeline INSTANCE = new DropShadowPipeline();

    private static final Identifier ID = Identifier.of("recoin", "pipeline/drop_shadow");
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_drop_shadow");
    private static final BlendFunction PREMULTIPLIED = new BlendFunction(
            SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA,
            SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA);
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(ID)
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("ShadowData", UniformType.UNIFORM_BUFFER)
                    .withBlend(PREMULTIPLIED)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1, 1, 1, 1);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private static final float[] NO_RADII = new float[4];

    private GpuBuffer vertexBuffer;
    private ByteBuffer data;

    private DropShadowPipeline() {
    }

    // Fully covered pixels share the same product of layer transparencies.
    private final float[] shadowLayers = new float[16];
    private final float[] shadowOpacity = new float[16];

    private float interiorOpacity(float layers) {
        int slot = (int) layers & (shadowLayers.length - 1);
        if (shadowLayers[slot] != layers) {
            float remaining = 1;
            for (int i = (int) layers; i > 0; i--) {
                float falloff = 1 - i / layers;
                remaining *= 1 - (int) (21 * falloff * falloff) / 255F;
            }
            shadowLayers[slot] = layers;
            shadowOpacity[slot] = 1 - remaining;
        }
        return shadowOpacity[slot];
    }

    public void drawHudShadow(float x, float y, float width, float height, float[] radii, float scale, float opacity) {
        // Dimasik uses two design pixels per HUD unit and a glow twice the corner radius.
        float step = scale * 0.5F;
        float reach = 2 * Math.max(Math.max(radii[0], radii[1]), Math.max(radii[2], radii[3]));
        if (step <= 0 || reach < step || opacity <= 0) return;
        int color = Render2DUtil.applyRenderAlpha(ColorUtil.multAlpha(0xFF0F131C, opacity));
        float layers = reach / step;
        // floor(21 * (1 - i/layers)^2) vanishes outside this radius.
        int last = (int) Math.ceil(layers * (1.0 - 1.0 / Math.sqrt(21)));
        draw(x, y, width, height, radii, reach, step, color, null, 3.0F, interiorOpacity(layers), last);
    }

    public void drawPanelShadow(float x, float y, float width, float height, float[] radii, float scale, float strength) {
        if (strength <= 0.001F) return;
        draw(x, y, width, height, radii, 16 * scale, 1.5F * scale,
                Render2DUtil.applyRenderAlpha(ColorUtil.multAlpha(0xB8000000, strength)));
    }

    public void draw(float x, float y, float width, float height, float[] radii,
                     float blurStrength, float spread, int color) {
        draw(x, y, width, height, radii, blurStrength, spread, color, null);
    }

    public void draw(float x, float y, float width, float height, float[] radii,
                     float blurStrength, float spread, int color, float[] clip) {
        draw(x, y, width, height, radii, blurStrength, spread, color, clip, 0.0F, 1.0F, 1.0F);
    }

    public void drawGlow(float x, float y, float width, float height, float sigma, int color,
                         float alphaLeft, float alphaRight, float[] clip) {
        draw(x, y, width, height, NO_RADII, sigma, 0.0F, color, clip, 1.0F, alphaLeft, alphaRight);
    }

    public void drawRoundGlow(float x, float y, float width, float height, float radius, float sigma, int color,
                              float[] clip) {
        java.util.Arrays.fill(roundRadii, radius);
        draw(x, y, width, height, roundRadii, sigma, 0.0F, color, clip, 2.0F, 1.0F, 1.0F);
    }

    private final float[] roundRadii = new float[4];

    private void draw(float x, float y, float width, float height, float[] radii,
                      float blurStrength, float spread, int color, float[] clip,
                      float mode, float alphaLeft, float alphaRight) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getFramebuffer() == null || width <= 0 || height <= 0 || (color >>> 24) == 0) return;

        float blur = Math.max(blurStrength, 0.0F);
        float safeSpread = Math.max(spread, 0.0F);
        float padding = mode == 3.0F ? alphaRight * safeSpread : safeSpread + blur * 3.0F;
        ensureInitialized();

        data.clear();
        data.putFloat(x - padding).putFloat(y - padding)
                .putFloat(width + padding * 2.0F).putFloat(height + padding * 2.0F);
        data.putFloat(client.getWindow().getScaledWidth()).putFloat(client.getWindow().getScaledHeight())
                .putFloat((float) client.getWindow().getScaledWidth() / Math.max(1, client.getFramebuffer().textureWidth))
                .putFloat((float) client.getWindow().getScaledHeight() / Math.max(1, client.getFramebuffer().textureHeight));
        data.putFloat(width).putFloat(height).putFloat(Math.max(blur, 0.001F)).putFloat(safeSpread);
        data.putFloat(radii[0]).putFloat(radii[1]).putFloat(radii[2]).putFloat(radii[3]);
        data.putFloat(((color >> 16) & 255) / 255.0F).putFloat(((color >> 8) & 255) / 255.0F)
                .putFloat((color & 255) / 255.0F).putFloat(((color >>> 24) & 255) / 255.0F);
        data.putFloat(mode).putFloat(alphaLeft).putFloat(alphaRight).putFloat(0.0F);
        data.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice effectUniform1 = EffectUniforms.write(data);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:drop_shadow_pass",
                client.getFramebuffer().getColorAttachmentView(), OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, vertexBuffer);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("ShadowData", effectUniform1);
            if (clip != null) {
                float scale = (float) client.getWindow().getScaleFactor();
                int clipX = Math.max(0, Math.round(clip[0] * scale));
                int clipY = Math.max(0, Math.round(client.getWindow().getHeight() - (clip[1] + clip[3]) * scale));
                pass.enableScissor(clipX, clipY, Math.max(0, Math.round(clip[2] * scale)), Math.max(0, Math.round(clip[3] * scale)));
            }
            pass.draw(0, 24);
        }
    }

    private void ensureInitialized() {
        if (data != null) return;
        data = MemoryUtil.memAlloc(96);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "recoin:drop_shadow_vertex",
                    GpuBuffer.USAGE_VERTEX, stack.malloc(4).putInt(0).flip());
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    public void close() {
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
        if (data != null) {
            MemoryUtil.memFree(data);
            data = null;
        }
    }
}
