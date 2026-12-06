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
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class HandFirePipeline implements AutoCloseable {
    private static final String PARAMS = "FireData";
    private static final String SOURCE = "SourceSampler";
    private static final String MASK = "MaskSampler";
    private static final Identifier VERTEX = shader("fire");
    private static final RenderPipeline DOWNSAMPLE = RenderPipelines.register(
            pipeline("downsample", shader("fire_blur")).withShaderDefine("DOWNSAMPLE_MASK").build());
    private static final RenderPipeline GAUSSIAN = RenderPipelines.register(
            pipeline("gaussian", shader("fire_blur")).withUniform(PARAMS, UniformType.UNIFORM_BUFFER).build());
    private static final RenderPipeline DISPLACE = RenderPipelines.register(
            pipeline("displace", shader("fire_displace")).withUniform(PARAMS, UniformType.UNIFORM_BUFFER).build());
    private static final RenderPipeline FLAME = RenderPipelines.register(
            pipeline("flame", shader("fire_flame")).withUniform(PARAMS, UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA).build());
    private static final RenderPipeline COMPOSITE = RenderPipelines.register(
            pipeline("composite", shader("fire_composite")).withSampler(MASK).withBlend(BlendFunction.ADDITIVE).build());

    private Target halfMask;
    private Target bloom;
    private Target blurScratch;
    private Target previousFire;
    private Target nextFire;
    private GpuBuffer vertex;
    private int width;
    private int height;
    private long lastFrameNanos;

    public void draw(GpuTextureView target, GpuTextureView mask, int width, int height, int color, int outerColor,
                     float intensity) {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        ensureTargets(encoder, width, height);
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        long now = System.nanoTime();
        float delta = lastFrameNanos == 0L ? 1.0F / 60.0F : Math.clamp((now - lastFrameNanos) / 1.0e9F, 0.0F, 0.1F);
        float time = Math.floorMod(now, 100_000_000_000L) / 1.0e9F;
        lastFrameNanos = now;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            run(encoder, DOWNSAMPLE, halfMask.view(), mask, linear, null);
            run(encoder, DOWNSAMPLE, bloom.view(), halfMask.view(), linear, null);
            ByteBuffer direction = stack.malloc(16);
            direction.putFloat(1.0F / bloom.view().getWidth(0)).putFloat(0.0F).putLong(0L).flip();
            run(encoder, GAUSSIAN, blurScratch.view(), bloom.view(), linear, EffectUniforms.write(direction));
            direction.clear();
            direction.putFloat(0.0F).putFloat(1.0F / bloom.view().getHeight(0)).putLong(0L).flip();
            run(encoder, GAUSSIAN, bloom.view(), blurScratch.view(), linear, EffectUniforms.write(direction));

            ByteBuffer displacement = stack.malloc(48);
            displacement.putFloat(0.0F).putFloat(0.2F * delta);
            displacement.putFloat(previousFire.view().getWidth(0)).putFloat(previousFire.view().getHeight(0));
            displacement.putFloat(0.04F).putFloat(time).putFloat(delta).putFloat(0.02F);
            displacement.putFloat(0.2F).putFloat(0.0F).putLong(0L).flip();
            run(encoder, DISPLACE, nextFire.view(), previousFire.view(), linear, EffectUniforms.write(displacement));

            ByteBuffer flame = stack.malloc(48);
            flame.putFloat(intensity).putFloat(0.0F).putFloat(0.0F).putFloat(delta);
            putColor(flame, color);
            putColor(flame, outerColor);
            flame.flip();
            run(encoder, FLAME, nextFire.view(), bloom.view(), linear, EffectUniforms.write(flame));
        }

        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:hand_fire_composite", target, OptionalInt.empty())) {
            pass.setPipeline(COMPOSITE);
            pass.setVertexBuffer(0, vertex);
            pass.bindTexture(SOURCE, nextFire.view(), linear);
            pass.bindTexture(MASK, mask, nearest);
            pass.draw(0, 3);
        }
        Target used = previousFire;
        previousFire = nextFire;
        nextFire = used;
    }

    private void run(CommandEncoder encoder, RenderPipeline pipeline, GpuTextureView target,
                     GpuTextureView source, GpuSampler sampler, GpuBufferSlice params) {
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:hand_fire", target, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setVertexBuffer(0, vertex);
            pass.bindTexture(SOURCE, source, sampler);
            if (params != null) pass.setUniform(PARAMS, params);
            pass.draw(0, 3);
        }
    }

    private void ensureTargets(CommandEncoder encoder, int width, int height) {
        if (width == this.width && height == this.height && previousFire != null) return;
        close();
        int halfWidth = Math.max(2, (width + 1) / 2);
        int halfHeight = Math.max(2, (height + 1) / 2);
        int quarterWidth = Math.max(2, (halfWidth + 1) / 2);
        int quarterHeight = Math.max(2, (halfHeight + 1) / 2);
        halfMask = createTarget("half_mask", TextureFormat.RED8, halfWidth, halfHeight);
        bloom = createTarget("bloom", TextureFormat.RED8, quarterWidth, quarterHeight);
        blurScratch = createTarget("blur_scratch", TextureFormat.RED8, quarterWidth, quarterHeight);
        previousFire = createTarget("previous", TextureFormat.RGBA8, halfWidth, halfHeight);
        nextFire = createTarget("next", TextureFormat.RGBA8, halfWidth, halfHeight);
        encoder.clearColorTexture(previousFire.texture(), 0);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            vertex = RenderSystem.getDevice().createBuffer(
                    () -> "recoin:hand_fire_vertex", GpuBuffer.USAGE_VERTEX, stack.malloc(4).putInt(0).flip());
        }
        this.width = width;
        this.height = height;
    }

    private static Target createTarget(String name, TextureFormat format, int width, int height) {
        GpuTexture texture = RenderSystem.getDevice().createTexture(() -> "recoin:hand_fire_" + name,
                GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, format, width, height, 1, 1);
        return new Target(texture, RenderSystem.getDevice().createTextureView(texture));
    }

    private static Identifier shader(String name) {
        return Identifier.of("minecraft", "core/recoin_hand_" + name);
    }

    private static RenderPipeline.Builder pipeline(String name, Identifier fragment) {
        return RenderPipeline.builder()
                .withLocation(Identifier.of("recoin", "pipeline/hand_fire_" + name))
                .withVertexShader(VERTEX).withFragmentShader(fragment)
                .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                .withSampler(SOURCE)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false);
    }

    private static void putColor(ByteBuffer buffer, int color) {
        buffer.putFloat(((color >>> 16) & 0xFF) / 255.0F);
        buffer.putFloat(((color >>> 8) & 0xFF) / 255.0F);
        buffer.putFloat((color & 0xFF) / 255.0F);
        buffer.putFloat(1.0F);
    }

    @Override
    public void close() {
        if (halfMask != null) halfMask.close();
        if (bloom != null) bloom.close();
        if (blurScratch != null) blurScratch.close();
        if (previousFire != null) previousFire.close();
        if (nextFire != null) nextFire.close();
        if (vertex != null) vertex.close();
        halfMask = null;
        bloom = null;
        blurScratch = null;
        previousFire = null;
        nextFire = null;
        vertex = null;
        lastFrameNanos = 0L;
    }

    private record Target(GpuTexture texture, GpuTextureView view) implements AutoCloseable {
        @Override
        public void close() {
            view.close();
            texture.close();
        }
    }
}
