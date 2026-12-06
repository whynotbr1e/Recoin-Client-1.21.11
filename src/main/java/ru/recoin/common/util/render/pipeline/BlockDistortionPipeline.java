package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import ru.recoin.common.util.color.ColorUtil;

import java.util.OptionalInt;

public final class BlockDistortionPipeline implements AutoCloseable {
    private static final int PARAM_SIZE = 128;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/block_distortion"))
            .withVertexShader(Identifier.of("minecraft", "core/target_scan"))
            .withFragmentShader(Identifier.of("minecraft", "core/recoin_block_distortion"))
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("Distortion", UniformType.UNIFORM_BUFFER)
            .withSampler("Scene").withSampler("SceneDepth")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build());

    private GpuBuffer uniforms;
    private GpuBuffer vertices;
    private GpuTexture scene;
    private GpuTextureView sceneView;

    public void draw(Framebuffer target, Matrix4f inverse, Box box, int tint, float opacity, float strength,
                     float blur, boolean throughWalls) {
        if (target == null || target.getColorAttachmentView() == null || target.getDepthAttachmentView() == null) return;
        int width = target.textureWidth;
        int height = target.textureHeight;
        if (width <= 0 || height <= 0) return;
        var device = RenderSystem.getDevice();
        if (scene == null || scene.getWidth(0) != width || scene.getHeight(0) != height) {
            closeScene();
            scene = device.createTexture(() -> "recoin:block_distortion_scene",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, width, height, 1, 1);
            sceneView = device.createTextureView(scene);
        }
        var encoder = device.createCommandEncoder();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            if (uniforms == null) {
                uniforms = device.createBuffer(() -> "recoin:block_distortion_uniforms",
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, PARAM_SIZE);
                vertices = device.createBuffer(() -> "recoin:block_distortion_vertex",
                        GpuBuffer.USAGE_VERTEX, stack.calloc(4));
            }
            var data = stack.malloc(PARAM_SIZE);
            inverse.get(data);
            data.position(64);
            data.putFloat((float) box.minX).putFloat((float) box.minY).putFloat((float) box.minZ).putFloat(strength);
            data.putFloat((float) box.maxX).putFloat((float) box.maxY).putFloat((float) box.maxZ).putFloat(blur);
            data.putFloat(ColorUtil.redf(tint)).putFloat(ColorUtil.greenf(tint)).putFloat(ColorUtil.bluef(tint)).putFloat(opacity);
            data.putFloat(1.0F / width).putFloat(1.0F / height).putFloat(throughWalls ? 1.0F : 0.0F)
                    .putFloat((System.currentTimeMillis() % 60000L) / 1000.0F);
            data.flip();
            encoder.writeToBuffer(uniforms.slice(), data);
        }
        encoder.copyTextureToTexture(target.getColorAttachment(), scene, 0, 0, 0, 0, 0, width, height);
        try (var pass = encoder.createRenderPass(() -> "recoin:block_distortion", target.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, vertices);
            pass.setUniform("Distortion", uniforms);
            pass.bindTexture("Scene", sceneView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.bindTexture("SceneDepth", target.getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.draw(0, 3);
        }
    }

    private void closeScene() {
        if (sceneView != null) sceneView.close();
        if (scene != null) scene.close();
        sceneView = null;
        scene = null;
    }

    @Override
    public void close() {
        closeScene();
        if (uniforms != null) uniforms.close();
        if (vertices != null) vertices.close();
        uniforms = null;
        vertices = null;
    }
}
