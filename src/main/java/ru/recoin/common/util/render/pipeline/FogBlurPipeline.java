package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;
import ru.recoin.common.util.logger.LoggerUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class FogBlurPipeline implements AutoCloseable {
    private static final float BUFFER_SCALE = 0.35F;
    private static final Identifier VERTEX = Identifier.of("recoin", "core/recoin_fog_blur");
    private static final RenderPipeline PREPARE = pipeline("fog_blur_prepare", "FogBlurData", "MainSampler", "DepthSampler");
    private static final RenderPipeline GAUSSIAN = pipeline("fog_gaussian", "FogBlurPass", "MainSampler");
    private static final RenderPipeline COMPOSITE = pipeline("fog_blur", "FogBlurData", "MainSampler", "BlurSampler", "DepthSampler");

    private final Matrix4f inverseProjection = new Matrix4f();
    private final GpuBuffer[] blurUniforms = new GpuBuffer[2];
    private final GpuTexture[] blurTextures = new GpuTexture[3];
    private final GpuTextureView[] blurViews = new GpuTextureView[3];
    private GpuBuffer uniforms;
    private GpuBuffer vertex;
    private ByteBuffer data;
    private GpuTexture copy;
    private GpuTextureView copyView;
    private int width, height;
    private boolean invalidPipelineLogged;
    private float lastStrength = Float.NaN;

    private static RenderPipeline pipeline(String name, String uniform, String... samplers) {
        var builder = RenderPipeline.builder().withLocation(Identifier.of("recoin", "pipeline/" + name))
                .withVertexShader(VERTEX).withFragmentShader(Identifier.of("recoin", "core/recoin_" + name))
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .withUniform(uniform, UniformType.UNIFORM_BUFFER)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false);
        for (String sampler : samplers) builder.withSampler(sampler);
        return RenderPipelines.register(builder.build());
    }

    public void draw(Matrix4f projection, float distance, float strength) {
        var framebuffer = MinecraftClient.getInstance().getFramebuffer();
        if (projection == null || !projection.isFinite() || Math.abs(projection.determinant()) <= 1.0E-12F
                || !Float.isFinite(distance) || !Float.isFinite(strength)
                || framebuffer == null || framebuffer.getColorAttachment() == null
                || framebuffer.getDepthAttachmentView() == null || strength <= 0.0F) return;
        int w = framebuffer.textureWidth, h = framebuffer.textureHeight;
        if (w <= 0 || h <= 0) return;
        var device = RenderSystem.getDevice();
        if (!device.precompilePipeline(PREPARE).isValid() || !device.precompilePipeline(GAUSSIAN).isValid()
                || !device.precompilePipeline(COMPOSITE).isValid()) {
            if (!invalidPipelineLogged) LoggerUtil.error("Fog blur shader is invalid; preserving the scene");
            invalidPipelineLogged = true;
            return;
        }
        ensureBuffers();
        ensureTextures(w, h, framebuffer.getColorAttachment().getFormat());
        data.clear();
        inverseProjection.set(projection).invert().get(data);
        data.position(64);
        data.putFloat(distance).putFloat(strength).putFloat(w).putFloat(h).flip();
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(framebuffer.getColorAttachment(), copy, 0, 0, 0, 0, 0, w, h);
        encoder.writeToBuffer(uniforms.slice(), data);
        var linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        var nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (var pass = encoder.createRenderPass(() -> "recoin:fog_prepare", blurViews[0], OptionalInt.empty())) {
            pass.setPipeline(PREPARE);
            pass.setVertexBuffer(0, vertex);
            pass.setUniform("FogBlurData", uniforms);
            pass.bindTexture("MainSampler", copyView, linear);
            pass.bindTexture("DepthSampler", framebuffer.getDepthAttachmentView(), nearest);
            pass.draw(0, 6);
        }
        int bw = blurTextures[0].getWidth(0), bh = blurTextures[0].getHeight(0);
        for (int axis = 0; axis < 2; axis++) {
            if (lastStrength != strength) {
                float sigma = Math.max(0.5F, strength * (axis == 0 ? bw / (float) w : bh / (float) h));
                data.clear().putFloat(axis == 0 ? 1.0F / bw : 0.0F).putFloat(axis == 1 ? 1.0F / bh : 0.0F)
                        .putFloat(sigma).putFloat(Math.min(18, (float) Math.ceil(sigma * 3.0F))).flip();
                encoder.writeToBuffer(blurUniforms[axis].slice(), data);
            }
            gaussianPass(encoder, axis);
        }
        lastStrength = strength;
        try (var pass = encoder.createRenderPass(() -> "recoin:fog_composite",
                framebuffer.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(COMPOSITE);
            pass.setVertexBuffer(0, vertex);
            pass.setUniform("FogBlurData", uniforms);
            pass.bindTexture("MainSampler", copyView, linear);
            pass.bindTexture("BlurSampler", blurViews[2], linear);
            pass.bindTexture("DepthSampler", framebuffer.getDepthAttachmentView(), nearest);
            pass.draw(0, 6);
        }
    }

    private void gaussianPass(CommandEncoder encoder, int axis) {
        try (var pass = encoder.createRenderPass(() -> "recoin:fog_gaussian", blurViews[axis + 1], OptionalInt.empty())) {
            pass.setPipeline(GAUSSIAN);
            pass.setVertexBuffer(0, vertex);
            pass.setUniform("FogBlurPass", blurUniforms[axis]);
            pass.bindTexture("MainSampler", blurViews[axis], RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.draw(0, 6);
        }
    }

    private void ensureBuffers() {
        if (data != null) return;
        try {
            data = MemoryUtil.memAlloc(80);
            uniforms = RenderSystem.getDevice().createBuffer(() -> "recoin:fog_uniforms",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 80);
            for (int axis = 0; axis < 2; axis++) {
                blurUniforms[axis] = RenderSystem.getDevice().createBuffer(() -> "recoin:fog_gaussian_uniforms",
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
            }
            ByteBuffer dummy = MemoryUtil.memAlloc(4).putInt(0).flip();
            try {
                vertex = RenderSystem.getDevice().createBuffer(() -> "recoin:fog_vertex", GpuBuffer.USAGE_VERTEX, dummy);
            } finally {
                MemoryUtil.memFree(dummy);
            }
        } catch (RuntimeException exception) {
            close();
            throw exception;
        }
    }

    private void ensureTextures(int w, int h, TextureFormat format) {
        if (copy != null && w == width && h == height && copy.getFormat() == format) return;
        closeTextures();
        try {
            copy = RenderSystem.getDevice().createTexture(() -> "recoin:fog_copy",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, format, w, h, 1, 1);
            copyView = RenderSystem.getDevice().createTextureView(copy);
            int bw = Math.max(1, Math.round(w * BUFFER_SCALE)), bh = Math.max(1, Math.round(h * BUFFER_SCALE));
            for (int index = 0; index < blurTextures.length; index++) {
                blurTextures[index] = RenderSystem.getDevice().createTexture(() -> "recoin:fog_intermediate",
                        GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, bw, bh, 1, 1);
                blurViews[index] = RenderSystem.getDevice().createTextureView(blurTextures[index]);
            }
            width = w;
            height = h;
        } catch (RuntimeException exception) {
            closeTextures();
            throw exception;
        }
    }

    private void closeTextures() {
        lastStrength = Float.NaN;
        for (int index = 0; index < blurTextures.length; index++) {
            if (blurViews[index] != null) blurViews[index].close();
            if (blurTextures[index] != null) blurTextures[index].close();
            blurViews[index] = null;
            blurTextures[index] = null;
        }
        if (copyView != null) copyView.close();
        if (copy != null) copy.close();
        copyView = null;
        copy = null;
    }

    @Override
    public void close() {
        invalidPipelineLogged = false;
        closeTextures();
        for (int axis = 0; axis < blurUniforms.length; axis++) {
            if (blurUniforms[axis] != null) blurUniforms[axis].close();
            blurUniforms[axis] = null;
        }
        if (uniforms != null) uniforms.close();
        if (vertex != null) vertex.close();
        if (data != null) MemoryUtil.memFree(data);
        uniforms = null;
        vertex = null;
        data = null;
    }
}
