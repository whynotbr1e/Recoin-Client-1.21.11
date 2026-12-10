package ru.recoin.implement.screens.menu;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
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
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryStack;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.pipeline.DropShadowPipeline;
import ru.recoin.common.util.render.pipeline.EffectUniforms;
import ru.recoin.implement.features.modules.render.Hud;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class MenuCloseEffect implements AutoCloseable {
    private static final Identifier SHADER = Identifier.of("recoin", "core/recoin_menu_particles");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("recoin", "pipeline/menu_particles"))
            .withVertexShader(SHADER).withFragmentShader(SHADER)
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("MenuParticlesData", UniformType.UNIFORM_BUFFER)
            .withSampler("MenuSampler")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build());
    private static final int COLUMNS = 64;
    private static final int ROWS = 40;
    private GpuTexture texture;
    private GpuTextureView textureView;
    private GpuBuffer vertices;
    private float x, y, width, height, radius;
    private int screenWidth, screenHeight;

    public boolean isCaptured() {
        return textureView != null;
    }

    public void capture(float x, float y, float width, float height, float radius) {
        close();
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer framebuffer = client.getFramebuffer();
        if (framebuffer == null || framebuffer.getColorAttachment() == null) return;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.radius = radius;
        screenWidth = client.getWindow().getScaledWidth();
        screenHeight = client.getWindow().getScaledHeight();
        texture = RenderSystem.getDevice().createTexture(() -> "recoin:menu_snapshot",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8, framebuffer.textureWidth, framebuffer.textureHeight, 1, 1);
        textureView = RenderSystem.getDevice().createTextureView(texture);
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                framebuffer.getColorAttachment(), texture, 0, 0, 0, 0, 0,
                framebuffer.textureWidth, framebuffer.textureHeight);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            vertices = RenderSystem.getDevice().createBuffer(() -> "recoin:menu_particles_vertex",
                    GpuBuffer.USAGE_VERTEX, stack.malloc(4).putInt(0).flip());
        }
    }

    public void draw(float progress) {
        if (!isCaptured()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (screenWidth != client.getWindow().getScaledWidth()
                || screenHeight != client.getWindow().getScaledHeight()) {
            close();
            return;
        }
        float scale = 1.0F;
        Hud hud = Hud.getInstance();
        if (hud == null || !hud.shouldDisableShadows(false, true)) {
            float strength = hud != null ? hud.getShadowStrength() : 0.0F;
            if (strength > 0.001F) {
                float r = radius * scale;
                DropShadowPipeline.INSTANCE.draw(x + width * (1.0F - scale) * 0.5F, y + height * (1.0F - scale) * 0.5F,
                        width * scale, height * scale, new float[]{r, r, r, r},
                        radius * scale, 1.5F * scale,
                        ColorUtil.multAlpha(0xB8000000, (1.0F - smoothStep(0.18F, 0.58F, progress)) * strength));
            }
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.malloc(64);
            data.putFloat(x).putFloat(y).putFloat(width).putFloat(height);
            data.putFloat(screenWidth).putFloat(screenHeight).putFloat(radius).putFloat(progress);
            data.putFloat(COLUMNS).putFloat(ROWS).putFloat(0).putFloat(0);
            data.putFloat(0).putFloat(0).putFloat(0).putFloat(0).flip();
            var uniform = EffectUniforms.write(data);
            var encoder = RenderSystem.getDevice().createCommandEncoder();
            try (RenderPass pass = encoder.createRenderPass(() -> "recoin:menu_particles",
                    client.getFramebuffer().getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(PIPELINE);
                pass.setVertexBuffer(0, vertices);
                pass.setUniform("MenuParticlesData", uniform);
                pass.bindTexture("MenuSampler", textureView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                pass.draw(0, COLUMNS * ROWS * 6);
            }
        }
    }

    private static float smoothStep(float start, float end, float value) {
        float t = Math.max(0.0F, Math.min(1.0F, (value - start) / (end - start)));
        return t * t * (3.0F - 2.0F * t);
    }

    @Override
    public void close() {
        if (textureView != null) textureView.close();
        if (texture != null) texture.close();
        if (vertices != null) vertices.close();
        textureView = null;
        texture = null;
        vertices = null;
    }
}
