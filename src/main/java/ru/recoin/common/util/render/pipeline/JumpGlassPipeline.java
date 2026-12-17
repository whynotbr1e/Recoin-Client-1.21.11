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
import java.util.List;
import java.util.OptionalInt;

public final class JumpGlassPipeline {
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_jump_glass");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/jump_glass"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.QUADS)
                    .withUniform("JumpGlassData", UniformType.UNIFORM_BUFFER)
                    .withSampler("SceneSampler")
                    .withSampler("DepthSampler")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(true).build());
    public static final int HEIGHT_SAMPLES = 32;
    public static final float NO_GROUND = 100.0F;
    private static final float BELOW = 0.6F;
    private static final float ABOVE = 0.15F;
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
    private static final int VERTICES_PER_BOX = 6 * 4;
    private static final int INDICES_PER_BOX = 6 * 6;
    private GpuBufferSlice[] ringUniforms = new GpuBufferSlice[8];
    private ByteBuffer data;
    private GpuTexture scene;
    private GpuTextureView sceneView;
    private GpuTexture depth;
    private GpuTextureView depthView;
    private int width;
    private int height;
    private float minGround;
    private float maxGround;
    private float stepScale;

    public JumpGlassPipeline() {
        for (int i = 0; i < corners.length; i++) corners[i] = new Vector3f();
    }

    public record Ring(float x, float y, float z, float radius, float tubeWidth, float tubeHeight,
                       float tubeY, float progress, int color, float[] ground) {
        float glassBound() {
            return radius + tubeWidth * 1.5F;
        }

        float extent() {
            return radius + tubeWidth * 3.0F + 0.15F;
        }

        float top() {
            return tubeY + tubeHeight * 1.3F + ABOVE;
        }

        float groundAt(int index) {
            float value = ground[index];
            return value > NO_GROUND * 0.5F ? value - NO_GROUND : value;
        }
    }

    public void draw(Matrix4f view, List<Ring> rings, float strength) {
        if (rings.isEmpty()) return;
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

        view.transformDirection(1.0F, 0.0F, 0.0F, axisX).normalize();
        view.transformDirection(0.0F, 1.0F, 0.0F, axisY).normalize();
        view.transformDirection(0.0F, 0.0F, 1.0F, axisZ).normalize();

        if (rings.size() > ringUniforms.length) ringUniforms = new GpuBufferSlice[rings.size()];
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION);
        int count = 0;
        for (Ring ring : rings) {
            view.transformPosition(ring.x, ring.y, ring.z, center);
            measureGround(ring);
            appendBox(buffer, view, ring);
            writeData(ring, strength, time);
            ringUniforms[count++] = EffectUniforms.write(data);
        }
        try (BuiltBuffer built = buffer.end()) {
            drawBoxes(encoder, framebuffer, built, transforms, count, directDepth != null ? directDepth : depthView);
        } finally {
            java.util.Arrays.fill(ringUniforms, 0, count, null);
        }
    }

    private void appendBox(BufferBuilder buffer, Matrix4f view, Ring ring) {
        float r = ring.extent();
        int i = 0;
        for (int yi = 0; yi < 2; yi++) {
            for (int zi = 0; zi < 2; zi++) {
                for (int xi = 0; xi < 2; xi++) {
                    view.transformPosition(ring.x + (xi == 0 ? -r : r),
                            ring.y + (yi == 0 ? minGround - BELOW : maxGround + ring.top()),
                            ring.z + (zi == 0 ? -r : r), corners[i++]);
                }
            }
        }
        face(buffer, 0, 1, 3, 2);
        face(buffer, 4, 5, 7, 6);
        face(buffer, 0, 1, 5, 4);
        face(buffer, 2, 3, 7, 6);
        face(buffer, 0, 2, 6, 4);
        face(buffer, 1, 3, 7, 5);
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

    private void measureGround(Ring ring) {
        minGround = Float.MAX_VALUE;
        maxGround = -Float.MAX_VALUE;
        float maxDelta = 0.0F;
        for (int i = 0; i < HEIGHT_SAMPLES; i++) {
            float h = ring.groundAt(i);
            minGround = Math.min(minGround, h);
            maxGround = Math.max(maxGround, h);
            maxDelta = Math.max(maxDelta, Math.abs(ring.groundAt((i + 1) % HEIGHT_SAMPLES) - h));
        }
        float spacing = Math.max(ring.radius * (float) (Math.PI * 2.0) / HEIGHT_SAMPLES, 0.01F);
        float slope = maxDelta / spacing;
        stepScale = Math.max(0.85F / (float) Math.sqrt(1.0F + slope * slope), 0.12F);
    }

    private void vertex(BufferBuilder buffer, int index) {
        Vector3f p = corners[index];
        buffer.vertex(p.x, p.y, p.z);
    }

    private void writeData(Ring ring, float strength, float time) {
        data.clear();
        data.putFloat(width).putFloat(height).putFloat(strength).putFloat(time);
        data.putFloat(center.x).putFloat(center.y).putFloat(center.z).putFloat(ring.radius);
        data.putFloat(axisX.x).putFloat(axisX.y).putFloat(axisX.z).putFloat(0.0F);
        data.putFloat(axisY.x).putFloat(axisY.y).putFloat(axisY.z).putFloat(0.0F);
        data.putFloat(axisZ.x).putFloat(axisZ.y).putFloat(axisZ.z).putFloat(0.0F);
        data.putFloat(((ring.color >> 16) & 0xFF) / 255.0F).putFloat(((ring.color >> 8) & 0xFF) / 255.0F)
                .putFloat((ring.color & 0xFF) / 255.0F).putFloat(ring.progress);
        data.putFloat(ring.tubeWidth).putFloat(ring.tubeHeight).putFloat(ring.tubeY).putFloat(ring.glassBound());
        data.putFloat(stepScale).putFloat(minGround).putFloat(maxGround).putFloat(0.0F);
        for (int i = 0; i < HEIGHT_SAMPLES; i++) data.putFloat(ring.ground[i]);
        data.flip();
    }

    private void drawBoxes(CommandEncoder encoder, Framebuffer framebuffer, BuiltBuffer built,
                         GpuBufferSlice transforms, int count, GpuTextureView sampledDepth) {
        BuiltBuffer.DrawParameters parameters = built.getDrawParameters();
        GpuBuffer vertices = parameters.format().uploadImmediateVertexBuffer(built.getBuffer());
        RenderSystem.ShapeIndexBuffer indices = RenderSystem.getSequentialBuffer(parameters.mode());
        GpuBuffer indexBuffer = indices.getIndexBuffer(INDICES_PER_BOX);
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:jump_glass",
                framebuffer.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.disableScissor();
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indexBuffer, indices.getIndexType());
            pass.bindTexture("SceneSampler", sceneView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.bindTexture("DepthSampler", sampledDepth, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            // Keep blend order and per-ring uniforms while sharing one vertex upload.
            for (int i = 0; i < count; i++) {
                pass.setUniform("JumpGlassData", ringUniforms[i]);
                pass.drawIndexed(i * VERTICES_PER_BOX, 0, INDICES_PER_BOX, 1);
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
        scene = RenderSystem.getDevice().createTexture(() -> "recoin:jump_glass_scene",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8,
                targetWidth, targetHeight, 1, 1);
        sceneView = RenderSystem.getDevice().createTextureView(scene);
        depth = null;
        depthView = null;
        if (copyDepth) {
            depth = RenderSystem.getDevice().createTexture(() -> "recoin:jump_glass_depth",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.DEPTH32,
                    targetWidth, targetHeight, 1, 1);
            depthView = RenderSystem.getDevice().createTextureView(depth);
        }
        width = targetWidth;
        height = targetHeight;
    }
}
