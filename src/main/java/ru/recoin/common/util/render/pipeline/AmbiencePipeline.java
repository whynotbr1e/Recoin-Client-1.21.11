package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class AmbiencePipeline {
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_ambience");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("recoin", "pipeline/ambience"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withSampler("Sampler1")
                    .withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());
    private static final int BUFFER_SIZE = 256;

    private final Matrix4f inverseProjection = new Matrix4f();
    private final Matrix4f cameraRotation = new Matrix4f();
    private final ScreenEffectResources resources = new ScreenEffectResources("recoin:ambience", BUFFER_SIZE);

    public void draw(Matrix4f projection, Camera camera, float time, float sunX, float sunY, float sunZ, float day,
                     float rays, float fog, float night, float slowMo) {
        Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachmentView() == null
                || fb.textureWidth <= 0 || fb.textureHeight <= 0) return;
        int w = fb.textureWidth, h = fb.textureHeight;
        resources.prepare(w, h);
        ByteBuffer data = resources.data;

        inverseProjection.set(projection).invert();
        cameraRotation.rotation(camera.getRotation());
        Vec3d cam = camera.getCameraPos();
        data.clear();
        inverseProjection.get(data);
        data.position(data.position() + 64);
        projection.get(data);
        data.position(data.position() + 64);
        cameraRotation.get(data);
        data.position(data.position() + 64);
        data.putFloat((float) cam.x).putFloat((float) cam.y).putFloat((float) cam.z).putFloat(0.0F);
        data.putFloat(w).putFloat(h).putFloat(time).putFloat(0.0F);
        data.putFloat(sunX).putFloat(sunY).putFloat(sunZ).putFloat(day);
        data.putFloat(rays).putFloat(fog).putFloat(night).putFloat(slowMo);
        data.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        boolean direct = ScreenPassPair.canProduce(fb);
        if (!direct) encoder.copyTextureToTexture(fb.getColorAttachment(), resources.color, 0, 0, 0, 0, 0, w, h);
        encoder.writeToBuffer(resources.uniform.slice(), data);
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:ambience", direct ? resources.colorView : fb.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, resources.vertex);
            pass.bindTexture("Sampler0", direct ? fb.getColorAttachmentView() : resources.colorView, linear);
            pass.bindTexture("Sampler1", fb.getDepthAttachmentView(), nearest);
            pass.setUniform("Uniforms", resources.uniform);
            pass.draw(0, 3);
        }
        if (direct) ScreenPassPair.produced(fb, resources.color);
    }

    public void close() {
        resources.close();
    }
}
