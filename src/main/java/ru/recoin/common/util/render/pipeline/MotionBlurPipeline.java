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

public final class MotionBlurPipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_motion_blur");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/motion_blur"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("MotionBlurData", UniformType.UNIFORM_BUFFER)
                    .withSampler("MainSampler")
                    .withSampler("DepthSampler")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());

    private static final int BUFFER_SIZE = 320;
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1, 1, 1, 1);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertex;
    private ByteBuffer data;
    private GpuTexture copyTexture;
    private GpuTextureView copyView;
    private int lastWidth, lastHeight;

    public void draw(Matrix4f mvInverse, Matrix4f projInverse,
                     Matrix4f prevModelView, Matrix4f prevProjection,
                     Vector3f cameraPos, Vector3f prevCameraPos,
                     float strength, int samples, boolean centered, boolean useDepth) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null) return;

        ensure();
        int w = fb.textureWidth, h = fb.textureHeight;
        ensureTextures(w, h);

        data.clear();
        mvInverse.get(data);
        data.position(data.position() + 64);
        projInverse.get(data);
        data.position(data.position() + 64);
        prevModelView.get(data);
        data.position(data.position() + 64);
        prevProjection.get(data);
        data.position(data.position() + 64);
        data.putFloat(cameraPos.x).putFloat(cameraPos.y).putFloat(cameraPos.z).putFloat(0);
        data.putFloat(prevCameraPos.x).putFloat(prevCameraPos.y).putFloat(prevCameraPos.z).putFloat(0);
        data.putFloat(strength).putFloat((float) samples).putFloat(centered ? 1f : 0f).putFloat(useDepth ? 1f : 0f);
        data.flip();

        int sz = data.remaining();
        if (uniformBuffer == null || uniformBuffer.size() < sz) {
            if (uniformBuffer != null) uniformBuffer.close();
            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:motion_blur_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, sz);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), copyTexture, 0, 0, 0, 0, 0, w, h);
        encoder.writeToBuffer(uniformBuffer.slice(), data);

        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "recoin:motion_blur_pass",
                fb.getColorAttachmentView(),
                OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, dummyVertex);
            pass.bindTexture("MainSampler", copyView, linear);
            try {
                GpuTextureView depthView = fb.getDepthAttachmentView();
                if (depthView != null) {
                    pass.bindTexture("DepthSampler", depthView, nearest);
                }
            } catch (Exception ignored) {
            }
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("MotionBlurData", uniformBuffer);
            pass.draw(0, 6);
        }
    }

    private void ensure() {
        if (data != null) return;
        data = MemoryUtil.memAlloc(BUFFER_SIZE);
        ByteBuffer d = MemoryUtil.memAlloc(4).putInt(0).flip();
        dummyVertex = RenderSystem.getDevice().createBuffer(() -> "recoin:motion_blur_vertex",
                GpuBuffer.USAGE_VERTEX, d);
        MemoryUtil.memFree(d);
    }

    private void ensureTextures(int w, int h) {
        if (copyTexture != null && lastWidth == w && lastHeight == h) return;
        if (copyView != null) { copyView.close(); copyView = null; }
        if (copyTexture != null) { copyTexture.close(); copyTexture = null; }
        copyTexture = RenderSystem.getDevice().createTexture(() -> "recoin:motion_blur_copy",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, w, h, 1, 1);
        copyView = RenderSystem.getDevice().createTextureView(copyTexture);
        lastWidth = w;
        lastHeight = h;
    }
}
