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
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class TVGlassPipeline {
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/tv_glass"))
                    .withVertexShader(Identifier.of("recoin", "core/recoin_jump_glass"))
                    .withFragmentShader(Identifier.of("recoin", "core/recoin_tv_glass"))
                    .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.QUADS)
                    .withUniform("TVGlassData", UniformType.UNIFORM_BUFFER)
                    .withSampler("SceneSampler")
                    .withSampler("DepthSampler")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(true).build());
    private static final Vector4f WHITE = new Vector4f(1.0F);
    private static final Vector3f OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private final Vector3f[] corners = new Vector3f[8];
    private final Vector3f center = new Vector3f();
    private final Vector3f axisX = new Vector3f();
    private final Vector3f axisY = new Vector3f();
    private final Vector3f axisZ = new Vector3f();
    private final Vector3f edgeA = new Vector3f();
    private final Vector3f edgeB = new Vector3f();
    private final Vector3f faceCenter = new Vector3f();
    private final Vector3f point = new Vector3f();
    private ByteBuffer data;
    private GpuTexture scene;
    private GpuTextureView sceneView;
    private GpuTexture depth;
    private GpuTextureView depthView;
    private int width;
    private int height;

    public TVGlassPipeline() {
        for (int i = 0; i < corners.length; i++) corners[i] = new Vector3f();
    }

    public record Frame(Vector3f origin, Vector3f right, Vector3f up, Vector3f normal,
                        float halfWidth, float halfHeight, float frameWidth, int color) {
        float tube() {
            return frameWidth * 0.5F;
        }

        float height() {
            return tube() * 0.85F;
        }

        float lineX() {
            return halfWidth + tube() * 0.55F;
        }

        float lineY() {
            return halfHeight + tube() * 0.55F;
        }
    }

    public void draw(Matrix4f view, Frame frame, float strength) {
        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachment() == null || framebuffer.getDepthAttachment() == null
                || framebuffer.getColorAttachmentView() == null
                || framebuffer.textureWidth <= 0 || framebuffer.textureHeight <= 0) return;
        GpuTextureView directDepth = ScreenEffectResources.sampleableDepth(framebuffer);
        ensure(framebuffer.textureWidth, framebuffer.textureHeight, directDepth == null);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(framebuffer.getColorAttachment(), scene, 0, 0, 0, 0, 0, width, height);
        if (directDepth == null) {
            encoder.copyTextureToTexture(framebuffer.getDepthAttachment(), depth, 0, 0, 0, 0, 0, width, height);
        }
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .write(RenderSystem.getModelViewMatrix(), WHITE, OFFSET, TEXTURE_MATRIX);
        float time = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;

        view.transformPosition(frame.origin(), center);
        view.transformDirection(frame.right(), axisX).normalize();
        view.transformDirection(frame.up(), axisY).normalize();
        view.transformDirection(frame.normal(), axisZ).normalize();

        BuiltBuffer built = buildBox(view, frame);
        if (built == null) return;
        writeData(frame, strength, time);
        drawBox(encoder, framebuffer, built, transforms, EffectUniforms.write(data),
                directDepth != null ? directDepth : depthView);
    }

    private BuiltBuffer buildBox(Matrix4f view, Frame frame) {
        float ex = frame.lineX() + frame.tube() * 1.6F + 0.05F;
        float ey = frame.lineY() + frame.tube() * 1.6F + 0.05F;
        float ez = frame.height() * 1.6F + 0.05F;
        int i = 0;
        for (int zi = 0; zi < 2; zi++) {
            for (int yi = 0; yi < 2; yi++) {
                for (int xi = 0; xi < 2; xi++) {
                    float x = xi == 0 ? -ex : ex;
                    float y = yi == 0 ? -ey : ey;
                    float z = zi == 0 ? -ez : ez;
                    point.set(frame.origin())
                            .fma(x, frame.right())
                            .fma(y, frame.up())
                            .fma(z, frame.normal());
                    view.transformPosition(point, corners[i++]);
                }
            }
        }
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION);
        face(buffer, 0, 1, 3, 2);
        face(buffer, 4, 5, 7, 6);
        face(buffer, 0, 1, 5, 4);
        face(buffer, 2, 3, 7, 6);
        face(buffer, 0, 2, 6, 4);
        face(buffer, 1, 3, 7, 5);
        return buffer.endNullable();
    }

    private void face(BufferBuilder buffer, int a, int b, int c, int d) {
        Vector3f p0 = corners[a];
        corners[b].sub(p0, edgeA);
        corners[c].sub(p0, edgeB);
        Vector3f normal = edgeA.cross(edgeB);
        faceCenter.set(p0).add(corners[c]).mul(0.5F);
        boolean inward = normal.dot(center.x - faceCenter.x, center.y - faceCenter.y, center.z - faceCenter.z) > 0.0F;
        if (inward) {
            vertex(buffer, a); vertex(buffer, b); vertex(buffer, c); vertex(buffer, d);
        } else {
            vertex(buffer, a); vertex(buffer, d); vertex(buffer, c); vertex(buffer, b);
        }
    }

    private void vertex(BufferBuilder buffer, int index) {
        Vector3f p = corners[index];
        buffer.vertex(p.x, p.y, p.z);
    }

    private void writeData(Frame frame, float strength, float time) {
        data.clear();
        data.putFloat(width).putFloat(height).putFloat(strength).putFloat(time);
        data.putFloat(center.x).putFloat(center.y).putFloat(center.z).putFloat(0.0F);
        data.putFloat(axisX.x).putFloat(axisX.y).putFloat(axisX.z).putFloat(0.0F);
        data.putFloat(axisY.x).putFloat(axisY.y).putFloat(axisY.z).putFloat(0.0F);
        data.putFloat(axisZ.x).putFloat(axisZ.y).putFloat(axisZ.z).putFloat(0.0F);
        data.putFloat(frame.lineX()).putFloat(frame.lineY()).putFloat(frame.tube()).putFloat(frame.height());
        data.putFloat(frame.tube() * 1.4F).putFloat(1.0F).putFloat(0.0F).putFloat(0.0F);
        data.putFloat(((frame.color() >> 16) & 0xFF) / 255.0F).putFloat(((frame.color() >> 8) & 0xFF) / 255.0F)
                .putFloat((frame.color() & 0xFF) / 255.0F).putFloat(0.0F);
        data.flip();
    }

    private void drawBox(CommandEncoder encoder, Framebuffer framebuffer, BuiltBuffer built,
                         GpuBufferSlice transforms, GpuBufferSlice uniform, GpuTextureView sampledDepth) {
        try (built) {
            BuiltBuffer.DrawParameters parameters = built.getDrawParameters();
            GpuBuffer vertices = parameters.format().uploadImmediateVertexBuffer(built.getBuffer());
            RenderSystem.ShapeIndexBuffer indices = RenderSystem.getSequentialBuffer(parameters.mode());
            GpuBuffer indexBuffer = indices.getIndexBuffer(parameters.indexCount());
            try (RenderPass pass = encoder.createRenderPass(() -> "recoin:tv_glass",
                    framebuffer.getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(PIPELINE);
                pass.disableScissor();
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indexBuffer, indices.getIndexType());
                pass.bindTexture("SceneSampler", sceneView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                pass.bindTexture("DepthSampler", sampledDepth, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setUniform("TVGlassData", uniform);
                pass.drawIndexed(0, 0, parameters.indexCount(), 1);
            }
        }
    }

    public void close() {
        if (sceneView != null) sceneView.close();
        if (scene != null) scene.close();
        if (depthView != null) depthView.close();
        if (depth != null) depth.close();
        if (data != null) MemoryUtil.memFree(data);
        sceneView = null;
        scene = null;
        depthView = null;
        depth = null;
        data = null;
        width = 0;
        height = 0;
    }

    private void ensure(int targetWidth, int targetHeight, boolean copyDepth) {
        if (data == null) data = MemoryUtil.memAlloc(256);
        if (scene != null && width == targetWidth && height == targetHeight && (depthView != null) == copyDepth) return;
        if (sceneView != null) sceneView.close();
        if (scene != null) scene.close();
        if (depthView != null) depthView.close();
        if (depth != null) depth.close();
        scene = RenderSystem.getDevice().createTexture(() -> "recoin:tv_glass_scene",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8,
                targetWidth, targetHeight, 1, 1);
        sceneView = RenderSystem.getDevice().createTextureView(scene);
        depth = null;
        depthView = null;
        if (copyDepth) {
            depth = RenderSystem.getDevice().createTexture(() -> "recoin:tv_glass_depth",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.DEPTH32,
                    targetWidth, targetHeight, 1, 1);
            depthView = RenderSystem.getDevice().createTextureView(depth);
        }
        width = targetWidth;
        height = targetHeight;
    }
}
