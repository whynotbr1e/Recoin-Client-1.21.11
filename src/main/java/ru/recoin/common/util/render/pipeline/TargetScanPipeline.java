package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class TargetScanPipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/target_scan");
    private static final BlendFunction ADDITIVE_BLEND = new BlendFunction(
            SourceFactor.SRC_ALPHA, DestFactor.ONE,
            SourceFactor.ZERO, DestFactor.ONE
    );

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("recoin", "pipeline/target_scan"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("ScanParams", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withSampler("Sampler1")
                    .withBlend(ADDITIVE_BLEND)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());

    private static final int BUFFER_SIZE = 128;

    private static GpuTexture terrainDepth;
    private static GpuTextureView terrainDepthView;
    private static boolean terrainDepthReady;

    private GpuBuffer uniformBuffer;
    private GpuBuffer dummyVertex;
    private ByteBuffer data;

    public static void captureTerrainDepth(Framebuffer main) {
        terrainDepthReady = false;
        if (main == null || main.getDepthAttachment() == null || main.textureWidth <= 0 || main.textureHeight <= 0) return;
        int w = main.textureWidth, h = main.textureHeight;
        if (terrainDepth == null || terrainDepth.isClosed() || terrainDepth.getWidth(0) != w || terrainDepth.getHeight(0) != h) {
            if (terrainDepthView != null) terrainDepthView.close();
            if (terrainDepth != null) terrainDepth.close();
            terrainDepth = RenderSystem.getDevice().createTexture(() -> "recoin:target_scan_terrain_depth",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.DEPTH32, w, h, 1, 1);
            terrainDepthView = RenderSystem.getDevice().createTextureView(terrainDepth);
        }
        RenderSystem.getDevice().createCommandEncoder()
                .copyTextureToTexture(main.getDepthAttachment(), terrainDepth, 0, 0, 0, 0, 0, w, h);
        terrainDepthReady = true;
    }

    public void draw(Matrix4f invMvp, float centerX, float centerY, float centerZ, float radius,
                     float bandY, float direction, float velocity, float time,
                     float minY, float maxY, float alpha, int color) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachmentView() == null || fb.getDepthAttachmentView() == null
                || fb.textureWidth <= 0 || fb.textureHeight <= 0) return;

        ensure();
        boolean masked = terrainDepthReady && terrainDepthView != null && !terrainDepthView.isClosed()
                && terrainDepth.getWidth(0) == fb.textureWidth && terrainDepth.getHeight(0) == fb.textureHeight;
        terrainDepthReady = false;

        data.clear();
        invMvp.get(data);
        data.position(data.position() + 64);
        data.putFloat(centerX).putFloat(centerY).putFloat(centerZ).putFloat(radius);
        data.putFloat(bandY).putFloat(direction).putFloat(velocity).putFloat(time);
        data.putFloat(minY).putFloat(maxY).putFloat(alpha).putFloat(masked ? 1.0F : 0.0F);
        data.putFloat(((color >> 16) & 0xFF) / 255.0F).putFloat(((color >> 8) & 0xFF) / 255.0F)
                .putFloat((color & 0xFF) / 255.0F).putFloat(((color >>> 24) & 0xFF) / 255.0F);
        data.flip();

        int sz = data.remaining();
        if (uniformBuffer == null || uniformBuffer.isClosed() || uniformBuffer.size() < sz) {
            if (uniformBuffer != null && !uniformBuffer.isClosed()) uniformBuffer.close();
            uniformBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:target_scan_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, sz);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToBuffer(uniformBuffer.slice(), data);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "recoin:target_scan_pass",
                fb.getColorAttachmentView(),
                OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, dummyVertex);
            GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            pass.bindTexture("Sampler0", fb.getDepthAttachmentView(), nearest);
            pass.bindTexture("Sampler1", masked ? terrainDepthView : fb.getDepthAttachmentView(), nearest);
            pass.setUniform("ScanParams", uniformBuffer);
            pass.draw(0, 3);
        }
    }

    private void ensure() {
        if (data != null) return;
        data = MemoryUtil.memAlloc(BUFFER_SIZE);
        ByteBuffer d = MemoryUtil.memAlloc(4).putInt(0).flip();
        dummyVertex = RenderSystem.getDevice().createBuffer(() -> "recoin:target_scan_vertex",
                GpuBuffer.USAGE_VERTEX, d);
        MemoryUtil.memFree(d);
    }
}
