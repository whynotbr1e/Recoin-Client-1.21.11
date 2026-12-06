package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import ru.recoin.implement.features.modules.render.PlayerGlass;
import ru.recoin.implement.features.modules.render.ShaderESP;

import java.util.OptionalInt;

public final class MenuAvatarPipeline implements AutoCloseable {
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/menu_avatar"))
            .withVertexShader(Identifier.of("minecraft", "core/recoin_player_glass"))
            .withFragmentShader(Identifier.of("minecraft", "core/recoin_menu_avatar"))
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("AvatarData", UniformType.UNIFORM_BUFFER)
            .withSampler("AvatarSampler").withSampler("BackgroundSampler")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
            .build());

    private final PlayerGlassPipeline glass = PlayerGlassPipeline.createPreviewPipeline();
    private final Vector4f sceneBounds = new Vector4f();
    private SimpleFramebuffer avatarTarget;
    private SimpleFramebuffer glassMask;
    private GpuBuffer vertices;

    public GpuTextureView renderGlass(GpuTextureView avatar, EntityGuiElementRenderState element, PlayerGlass module) {
        ensure(avatar);
        if (glassMask == null) {
            glassMask = new SimpleFramebuffer("recoin:menu_avatar_mask", avatar.getWidth(0), avatar.getHeight(0), false);
        }
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer background = client.getFramebuffer();
        float viewportWidth = client.getWindow().getScaledWidth();
        float viewportHeight = client.getWindow().getScaledHeight();
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.clearDepthTexture(avatarTarget.getDepthAttachment(), 1.0D);
        sceneBounds.set(element.x1() / viewportWidth, 1.0F - element.y2() / viewportHeight,
                (element.x2() - element.x1()) / viewportWidth, (element.y2() - element.y1()) / viewportHeight);
        draw(encoder, avatarTarget, avatar, background.getColorAttachmentView(), 1, 0, 0, 0, 0, 0);
        module.capture(avatarTarget, glass);
        draw(encoder, glassMask, avatar, avatar, 0, 0, 0, 0, 0, 0);
        draw(encoder, avatarTarget, avatar, avatar, 4, 0, 0, 0, 0, 0);
        encoder.clearDepthTexture(avatarTarget.getDepthAttachment(), 0.0D);
        module.draw(avatarTarget, glassMask, glass);
        return avatarTarget.getColorAttachmentView();
    }

    public GpuTextureView renderGlow(GpuTextureView avatar, ShaderESP module) {
        ensure(avatar);
        draw(RenderSystem.getDevice().createCommandEncoder(), avatarTarget, avatar, avatar, 2, module.getGlowColor(),
                module.isCustomColor() ? 1.0F : 0.0F, module.getGlowRadius(), module.getGlowIntensity(),
                module.getFillOpacity(), module.hasOutline() ? 1.0F : 0.0F, module.getBrightness(),
                module.hasShimmer() ? 1.0F : 0.0F);
        return avatarTarget.getColorAttachmentView();
    }

    public GpuTextureView renderHitColor(GpuTextureView avatar, int color, float pulse) {
        ensure(avatar);
        draw(RenderSystem.getDevice().createCommandEncoder(), avatarTarget, avatar, avatar, 3, color,
                pulse * (color >>> 24) / 255.0F, 0, 0, 0);
        return avatarTarget.getColorAttachmentView();
    }

    private void ensure(GpuTextureView avatar) {
        int width = avatar.getWidth(0);
        int height = avatar.getHeight(0);
        if (avatarTarget == null) {
            avatarTarget = new SimpleFramebuffer("recoin:menu_avatar", width, height, true);
        } else if (avatarTarget.textureWidth != width || avatarTarget.textureHeight != height) {
            avatarTarget.resize(width, height);
            if (glassMask != null) glassMask.resize(width, height);
        }
        if (vertices == null) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                vertices = RenderSystem.getDevice().createBuffer(() -> "recoin:menu_avatar_vertices",
                        GpuBuffer.USAGE_VERTEX, stack.malloc(4).putInt(0).flip());
            }
        }
    }

    private void draw(CommandEncoder encoder, Framebuffer target, GpuTextureView avatar, GpuTextureView background,
                      int mode, int color, float alpha, float radius, float intensity, float fill) {
        draw(encoder, target, avatar, background, mode, color, alpha, radius, intensity, fill, 0.0F, 1.0F, 0.0F);
    }

    private void draw(CommandEncoder encoder, Framebuffer target, GpuTextureView avatar, GpuTextureView background,
                      int mode, int color, float alpha, float radius, float intensity, float fill,
                      float outline, float brightness, float shimmer) {
        GpuBufferSlice uniforms;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            float phase = Math.floorMod(System.nanoTime(), 4_000_000_000L) / 4e9F;
            var data = Std140Builder.onStack(stack, 64)
                    .putVec4(sceneBounds.x, sceneBounds.y, sceneBounds.z, sceneBounds.w)
                    .putVec4((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, alpha)
                    .putVec4(mode, radius, intensity, fill)
                    .putVec4(outline, brightness, shimmer, phase)
                    .get();
            uniforms = EffectUniforms.write(data);
        }
        try (RenderPass pass = encoder.createRenderPass(() -> "recoin:menu_avatar", target.getColorAttachmentView(),
                OptionalInt.empty())) {
            var sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, vertices);
            pass.bindTexture("AvatarSampler", avatar, sampler);
            pass.bindTexture("BackgroundSampler", background, sampler);
            pass.setUniform("AvatarData", uniforms);
            pass.draw(0, 6);
        }
    }

    @Override
    public void close() {
        glass.close();
        if (avatarTarget != null) avatarTarget.delete();
        if (glassMask != null) glassMask.delete();
        if (vertices != null) vertices.close();
        avatarTarget = null;
        glassMask = null;
        vertices = null;
    }
}
