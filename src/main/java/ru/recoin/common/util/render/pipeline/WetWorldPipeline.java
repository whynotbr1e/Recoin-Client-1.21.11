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
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class WetWorldPipeline {
    private static final Identifier SHADER = Identifier.of("recoin", "core/wet_world");
    private static final BlendFunction REPLACE_BLEND = new BlendFunction(
            SourceFactor.ONE, DestFactor.ZERO,
            SourceFactor.ONE, DestFactor.ZERO
    );

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("recoin", "pipeline/wet_world"))
                    .withVertexShader(SHADER).withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withSampler("Sampler1")
                    .withBlend(REPLACE_BLEND)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false).withCull(false).build());

    private static final int BUFFER_SIZE = 288;

    private final ScreenEffectResources resources = new ScreenEffectResources("recoin:wet_world", BUFFER_SIZE);

    public void draw(Matrix4f proj, Matrix4f invProj, Matrix4f viewRot, Vector3f camPos, float fov, float time) {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachmentView() == null
                || fb.textureWidth <= 0 || fb.textureHeight <= 0) return;

        int w = fb.textureWidth, h = fb.textureHeight;
        resources.prepare(w, h);
        ByteBuffer data = resources.data;

        float fogStart = 16.0F * 12.0F * 0.75F;
        float fogEnd = 16.0F * 12.0F;
        if (client.options != null) {
            int viewDist = client.options.getClampedViewDistance();
            fogEnd = viewDist * 16.0F;
            fogStart = fogEnd * 0.75F;
        }

        data.clear();
        invProj.get(data);
        data.position(data.position() + 64);
        proj.get(data);
        data.position(data.position() + 64);
        viewRot.get(data);
        data.position(data.position() + 64);
        data.putFloat(camPos.x).putFloat(camPos.y).putFloat(camPos.z).putFloat(fov);
        data.putFloat((float) w).putFloat((float) h).putFloat(0.0F).putFloat(0.0F);
        data.putFloat(0.85F).putFloat(0.30F).putFloat(time).putFloat(0.0F);
        data.putFloat(2.0F).putFloat(1.0F).putFloat(1.0F).putFloat(0.0F);
        data.putFloat(fogStart).putFloat(fogEnd).putFloat(0.0F).putFloat(0.0F);
        data.putFloat(0.0F).putFloat(0.0F).putFloat(0.0F).putFloat(0.0F);
        data.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        boolean direct = ScreenPassPair.canProduce(fb);
        if (!direct) encoder.copyTextureToTexture(fb.getColorAttachment(), resources.color, 0, 0, 0, 0, 0, w, h);
        encoder.writeToBuffer(resources.uniform.slice(), data);

        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "recoin:wet_world_pass",
                direct ? resources.colorView : fb.getColorAttachmentView(),
                OptionalInt.empty())) {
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
