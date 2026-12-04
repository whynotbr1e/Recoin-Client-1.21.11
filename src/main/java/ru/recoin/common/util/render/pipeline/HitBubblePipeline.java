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
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class HitBubblePipeline {
    private static final RenderPipeline BUBBLE = create("recoin_hit_bubble", "hit_bubble");
    private static final RenderPipeline HAZE = create("recoin_crystal_haze", "crystal_haze");
    private final RenderPipeline PIPELINE;

    public HitBubblePipeline() {
        this(false);
    }

    public HitBubblePipeline(boolean haze) {
        PIPELINE = haze ? HAZE : BUBBLE;
    }

    private static RenderPipeline create(String shaderName, String location) {
        Identifier shader = Identifier.of("minecraft", "core/" + shaderName);
        return RenderPipelines.register(
                RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                        .withLocation(Identifier.of("recoin", "pipeline/" + location))
                        .withVertexShader(Identifier.of("minecraft", "core/recoin_hit_bubble")).withFragmentShader(shader)
                        .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                        .withUniform("BubbleData", UniformType.UNIFORM_BUFFER)
                        .withSampler("SceneSampler")
                        .withBlend(BlendFunction.TRANSLUCENT)
                        .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                        .withDepthWrite(false).withCull(false).build());
    }
    private static final Vector4f WHITE = new Vector4f(1.0F);
    private static final Vector3f OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    private GpuBuffer uniform;
    private ByteBuffer data;
    private GpuTexture scene;
    private GpuTextureView sceneView;
    private int width;
    private int height;

    public void draw(BuiltBuffer built, float strength) {
        try (built) {
            Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
            if (framebuffer == null || framebuffer.getColorAttachment() == null
                    || framebuffer.getColorAttachmentView() == null
                    || framebuffer.textureWidth <= 0 || framebuffer.textureHeight <= 0) return;
            ensure(framebuffer.textureWidth, framebuffer.textureHeight);
            data.clear();
            data.putFloat(width).putFloat(height).putFloat(strength)
                    .putFloat((System.currentTimeMillis() % 100_000L) / 1000.0F).flip();
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(framebuffer.getColorAttachment(), scene, 0, 0, 0, 0, 0, width, height);
            encoder.writeToBuffer(uniform.slice(), data);
            BuiltBuffer.DrawParameters parameters = built.getDrawParameters();
            GpuBuffer vertices = parameters.format().uploadImmediateVertexBuffer(built.getBuffer());
            RenderSystem.ShapeIndexBuffer indices = RenderSystem.getSequentialBuffer(parameters.mode());
            GpuBuffer indexBuffer = indices.getIndexBuffer(parameters.indexCount());
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                    .write(RenderSystem.getModelViewMatrix(), WHITE, OFFSET, TEXTURE_MATRIX);
            try (RenderPass pass = encoder.createRenderPass(() -> "recoin:hit_bubble",
                    framebuffer.getColorAttachmentView(), OptionalInt.empty(),
                    framebuffer.useDepthAttachment ? framebuffer.getDepthAttachmentView() : null, OptionalDouble.empty())) {
                pass.setPipeline(PIPELINE);
                pass.disableScissor();
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indexBuffer, indices.getIndexType());
                pass.bindTexture("SceneSampler", sceneView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setUniform("BubbleData", uniform);
                pass.drawIndexed(0, 0, parameters.indexCount(), 1);
            }
        }
    }

    public void close() {
        if (sceneView != null) sceneView.close();
        if (scene != null) scene.close();
        if (uniform != null) uniform.close();
        if (data != null) MemoryUtil.memFree(data);
        sceneView = null;
        scene = null;
        uniform = null;
        data = null;
        width = 0;
        height = 0;
    }

    private void ensure(int targetWidth, int targetHeight) {
        if (data == null) {
            data = MemoryUtil.memAlloc(16);
            uniform = RenderSystem.getDevice().createBuffer(() -> "recoin:hit_bubble_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
        }
        if (scene != null && width == targetWidth && height == targetHeight) return;
        if (sceneView != null) sceneView.close();
        if (scene != null) scene.close();
        scene = RenderSystem.getDevice().createTexture(() -> "recoin:hit_bubble_scene",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8,
                targetWidth, targetHeight, 1, 1);
        sceneView = RenderSystem.getDevice().createTextureView(scene);
        width = targetWidth;
        height = targetHeight;
    }
}
