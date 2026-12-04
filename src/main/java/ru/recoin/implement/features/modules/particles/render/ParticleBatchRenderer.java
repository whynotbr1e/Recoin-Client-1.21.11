package ru.recoin.implement.features.modules.particles.render;

import ru.recoin.compat.render.BufferRenderer;

import com.mojang.blaze3d.vertex.VertexFormat;

import ru.recoin.compat.render.GlStateManager;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.api.feature.module.IParticleModule;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.particle.ParticleColorUtil;
import ru.recoin.compat.render.ShaderProgramKeys;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.*;

public class ParticleBatchRenderer implements QuickImports {
    private static final Identifier FIREFLY_TEXTURE = Identifier.of("textures/particles/firefly.png");
    private static final Identifier BLOOM_TEXTURE = Identifier.of("textures/bloom.png");
    private static final float BLOOM_STRENGTH = 0.4F;
    private static final int MATRIX_POOL_SIZE = 8192;
    private static final int MATRIX_POOL_WARM_SIZE = 512;
    private static final Queue<Matrix4f> MATRIX_POOL = new ArrayDeque<>(MATRIX_POOL_SIZE);

    static {
        for (int i = 0; i < MATRIX_POOL_WARM_SIZE; i++) {
            MATRIX_POOL.offer(new Matrix4f());
        }
    }

    private static final Queue<TexturedParticleData> TEXTURED_PARTICLES = new ArrayDeque<>();
    private static final Queue<CubeParticleData> CUBE_PARTICLES = new ArrayDeque<>();
    private static final Queue<PyramidParticleData> PYRAMID_PARTICLES = new ArrayDeque<>();
    private static final Queue<TextParticleData> TEXT_PARTICLES = new ArrayDeque<>();
    private static final Queue<BloomParticleData> BLOOM_PARTICLES = new ArrayDeque<>();
    private static final Queue<FireflyTrailData> FIREFLY_TRAILS = new ArrayDeque<>();
    private static final Queue<BubbleParticleData> BUBBLE_PARTICLES = new ArrayDeque<>();
    private static final Queue<Line3DParticleData> LINE_3D_PARTICLES = new ArrayDeque<>();

    private static final Map<Identifier, List<TexturedParticleData>> TEXTURED_GROUPS = new HashMap<>();
    private static final Map<Identifier, List<AmbientTexturedParticleData>> AMBIENT_GROUPS = new HashMap<>();
    private static final Map<Identifier, List<BubbleParticleData>> BUBBLE_GROUPS = new HashMap<>();

    private static final float SQRT_3 = (float) Math.sqrt(3);
    private static final float SQRT_6 = (float) Math.sqrt(6);

    private static Matrix4f acquireMatrix(Matrix4f source) {
        Matrix4f matrix = MATRIX_POOL.poll();
        if (matrix == null) {
            matrix = new Matrix4f();
        }
        return matrix.set(source);
    }

    private static void releaseMatrix(Matrix4f matrix) {
        if (MATRIX_POOL.size() < MATRIX_POOL_SIZE) {
            MATRIX_POOL.offer(matrix);
        }
    }

    public static void queueTexturedParticle(MatrixStack matrices, Identifier texture, float size,
                                             float alpha, int color, boolean useVertexGradient,
                                             int[] gradientColors, IParticleModule module) {
        TEXTURED_PARTICLES.add(new TexturedParticleData(
                acquireMatrix(matrices.peek().getPositionMatrix()),
                texture, size, alpha, color, useVertexGradient, gradientColors, module
        ));
    }


    public static void queueTexturedParticle(Matrix4f matrix, float offsetX, float offsetY, Identifier texture,
                                             float size, float alpha, int color) {
        TEXTURED_PARTICLES.add(new TexturedParticleData(
                acquireMatrix(matrix).translate(offsetX, offsetY, 0.0F),
                texture, size, alpha, color, false, null, null
        ));
    }

    public static void queueCubeParticle(MatrixStack matrices, float size, float alpha, int color) {
        CUBE_PARTICLES.add(new CubeParticleData(
                acquireMatrix(matrices.peek().getPositionMatrix()),
                size, alpha, color
        ));
    }

    public static void queuePyramidParticle(MatrixStack matrices, float size, float alpha, int color) {
        PYRAMID_PARTICLES.add(new PyramidParticleData(
                acquireMatrix(matrices.peek().getPositionMatrix()),
                size, alpha, color
        ));
    }

    public static void queueTextParticle(MatrixStack matrices, String text, int color) {
        TEXT_PARTICLES.add(new TextParticleData(
                acquireMatrix(matrices.peek().getPositionMatrix()),
                text, color
        ));
    }

    public static void queueBloomParticle(MatrixStack matrices, float size, float alpha,
                                          boolean useVertexGradient, int[] gradientColors,
                                          IParticleModule module, int colorOffset) {
        BLOOM_PARTICLES.add(new BloomParticleData(
                acquireMatrix(matrices.peek().getPositionMatrix()),
                size, alpha, useVertexGradient, gradientColors, module, colorOffset
        ));
    }

    public static void queueFireflyTrail(Matrix4f matrix, float size, int color) {
        FIREFLY_TRAILS.add(new FireflyTrailData(acquireMatrix(matrix), size, color));
    }

    public static void queueBubble(MatrixStack matrices, Identifier texture, float scale,
                                   int color1, int color2, int color3, int color4) {
        BUBBLE_PARTICLES.add(new BubbleParticleData(
                acquireMatrix(matrices.peek().getPositionMatrix()),
                texture, scale, color1, color2, color3, color4
        ));
    }

    public static void queueLine3DParticle(MatrixStack matrices, float size, float alpha, int color) {
        LINE_3D_PARTICLES.add(new Line3DParticleData(acquireMatrix(matrices.peek().getPositionMatrix()), size, alpha, color));
    }

    public static void clearFrameBatches() {
        TEXTURED_PARTICLES.clear();
        AMBIENT_TEXTURED_PARTICLES.clear();
        CUBE_PARTICLES.clear();
        PYRAMID_PARTICLES.clear();
        TEXT_PARTICLES.clear();
        BLOOM_PARTICLES.clear();
        FIREFLY_TRAILS.clear();
        BUBBLE_PARTICLES.clear();
        LINE_3D_PARTICLES.clear();
        TEXTURED_GROUPS.clear();
        AMBIENT_GROUPS.clear();
        BUBBLE_GROUPS.clear();
    }

    public static void renderBatches() {
        if (!BLOOM_PARTICLES.isEmpty()) {
            renderBloomBatch();
        }

        if (!TEXTURED_PARTICLES.isEmpty()) {
            renderTexturedBatch();
        }

        if (!AMBIENT_TEXTURED_PARTICLES.isEmpty()) {
            renderAmbientTexturedBatch();
        }

        if (!FIREFLY_TRAILS.isEmpty()) {
            renderFireflyBatch();
        }

        if (!CUBE_PARTICLES.isEmpty()) {
            renderCubeBatch();
        }

        if (!PYRAMID_PARTICLES.isEmpty()) {
            renderPyramidBatch();
        }

        if (!TEXT_PARTICLES.isEmpty()) {
            renderTextBatch();
        }

        if (!BUBBLE_PARTICLES.isEmpty()) {
            renderBubbleBatch();
        }

        if (!LINE_3D_PARTICLES.isEmpty()) {
            renderLine3DBatch();
        }
    }

    private static void renderTexturedBatch() {
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        TEXTURED_GROUPS.clear();
        while (!TEXTURED_PARTICLES.isEmpty()) {
            TexturedParticleData data = TEXTURED_PARTICLES.poll();
            TEXTURED_GROUPS.computeIfAbsent(data.texture, k -> new ArrayList<>()).add(data);
        }

        TEXTURED_GROUPS.forEach((texture, particles) -> {
            LegacyRenderSystem.setShaderTexture(0, texture);
            BufferBuilder bufferBuilder = Tessellator.getInstance().begin(
                    VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR
            );

            for (TexturedParticleData data : particles) {
                if (data.useVertexGradient && data.gradientColors != null) {
                    int col1 = ColorUtil.multDark(ParticleColorUtil.getVertexGradientColor(0, data.gradientColors, data.alpha), data.alpha);
                    int col2 = ColorUtil.multDark(ParticleColorUtil.getVertexGradientColor(90, data.gradientColors, data.alpha), data.alpha);
                    int col3 = ColorUtil.multDark(ParticleColorUtil.getVertexGradientColor(180, data.gradientColors, data.alpha), data.alpha);
                    int col4 = ColorUtil.multDark(ParticleColorUtil.getVertexGradientColor(270, data.gradientColors, data.alpha), data.alpha);

                    bufferBuilder.vertex(data.matrix, 0, data.size, 0).texture(0, 1).color(col1);
                    bufferBuilder.vertex(data.matrix, data.size, data.size, 0).texture(1, 1).color(col2);
                    bufferBuilder.vertex(data.matrix, data.size, 0, 0).texture(1, 0).color(col3);
                    bufferBuilder.vertex(data.matrix, 0, 0, 0).texture(0, 0).color(col4);
                } else {
                    int col = ColorUtil.multDark(data.color, data.alpha);
                    bufferBuilder.vertex(data.matrix, 0, data.size, 0).texture(0, 1).color(col);
                    bufferBuilder.vertex(data.matrix, data.size, data.size, 0).texture(1, 1).color(col);
                    bufferBuilder.vertex(data.matrix, data.size, 0, 0).texture(1, 0).color(col);
                    bufferBuilder.vertex(data.matrix, 0, 0, 0).texture(0, 0).color(col);
                }
                releaseMatrix(data.matrix);
            }

            BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());
        });

        LegacyRenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.disableDepthTest();
    }

    private static void renderCubeBatch() {
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.depthMask(false);

        BufferBuilder bufferBuilder = Tessellator.getInstance().begin(
                VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR
        );

        while (!CUBE_PARTICLES.isEmpty()) {
            CubeParticleData data = CUBE_PARTICLES.poll();
            float r = ((data.color >> 16) & 0xFF) / 255f;
            float g = ((data.color >> 8) & 0xFF) / 255f;
            float b = (data.color & 0xFF) / 255f;
            float a = ((data.color >> 24) & 0xFF) / 255f;
            float half = data.size / 2f;

            bufferBuilder.vertex(data.matrix, -half, -half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, -half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, -half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, -half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, -half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, -half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, -half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, -half, -half).color(r, g, b, a);

            bufferBuilder.vertex(data.matrix, -half, half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, half, -half).color(r, g, b, a);

            bufferBuilder.vertex(data.matrix, -half, -half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, -half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, -half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, -half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, half, half).color(r, g, b, a);

            bufferBuilder.vertex(data.matrix, -half, -half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, -half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, -half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, half, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -half, -half, half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, half, -half).color(r, g, b, a);

            releaseMatrix(data.matrix);
        }

        BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.disableDepthTest();
    }

    private static void renderPyramidBatch() {
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.depthMask(false);

        BufferBuilder bufferBuilder = Tessellator.getInstance().begin(
                VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR
        );

        while (!PYRAMID_PARTICLES.isEmpty()) {
            PyramidParticleData data = PYRAMID_PARTICLES.poll();
            float r = ((data.color >> 16) & 0xFF) / 255f;
            float g = ((data.color >> 8) & 0xFF) / 255f;
            float b = (data.color & 0xFF) / 255f;
            float a = ((data.color >> 24) & 0xFF) / 255f;

            float v1x = 0f, v1y = 0f, v1z = data.size * SQRT_6 / 4f;
            float v2x = -data.size / 2f, v2y = -data.size * SQRT_3 / 6f, v2z = -data.size * SQRT_6 / 12f;
            float v3x = data.size / 2f, v3y = -data.size * SQRT_3 / 6f, v3z = -data.size * SQRT_6 / 12f;
            float v4x = 0f, v4y = data.size * SQRT_3 / 3f, v4z = -data.size * SQRT_6 / 12f;

            bufferBuilder.vertex(data.matrix, v2x, v2y, v2z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v3x, v3y, v3z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v3x, v3y, v3z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v4x, v4y, v4z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v4x, v4y, v4z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v2x, v2y, v2z).color(r, g, b, a);

            bufferBuilder.vertex(data.matrix, v1x, v1y, v1z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v2x, v2y, v2z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v1x, v1y, v1z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v3x, v3y, v3z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v1x, v1y, v1z).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, v4x, v4y, v4z).color(r, g, b, a);

            releaseMatrix(data.matrix);
        }

        BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.disableDepthTest();
    }

    private static void renderTextBatch() {
        while (!TEXT_PARTICLES.isEmpty()) {
            TextParticleData data = TEXT_PARTICLES.poll();
            float textX = -mc.textRenderer.getWidth(data.text) / 2f;
            mc.textRenderer.draw(data.text, textX, 0, data.color, false, data.matrix,
                    mc.getBufferBuilders().getEntityVertexConsumers(),
                    net.minecraft.client.font.TextRenderer.TextLayerType.NORMAL, 0, 0xF000F0);
            releaseMatrix(data.matrix);
        }
    }

    private static void renderBloomBatch() {
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.setShaderTexture(0, BLOOM_TEXTURE);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        BufferBuilder bufferBuilder = Tessellator.getInstance().begin(
                VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR
        );

        while (!BLOOM_PARTICLES.isEmpty()) {
            BloomParticleData data = BLOOM_PARTICLES.poll();
            float half = data.size / 2f;
            float alpha = Math.max(0.0F, Math.min(1.0F, data.alpha)) * BLOOM_STRENGTH;

            if (data.useVertexGradient && data.gradientColors != null && data.gradientColors.length > 0) {
                int col1 = ColorUtil.multAlpha(ParticleColorUtil.getVertexGradientColor(data.colorOffset + 0, data.gradientColors, 1.0F), alpha);
                int col2 = ColorUtil.multAlpha(ParticleColorUtil.getVertexGradientColor(data.colorOffset + 90, data.gradientColors, 1.0F), alpha);
                int col3 = ColorUtil.multAlpha(ParticleColorUtil.getVertexGradientColor(data.colorOffset + 180, data.gradientColors, 1.0F), alpha);
                int col4 = ColorUtil.multAlpha(ParticleColorUtil.getVertexGradientColor(data.colorOffset + 270, data.gradientColors, 1.0F), alpha);

                bufferBuilder.vertex(data.matrix, -half, half, 0).texture(0.0F, 1.0F).color(col1);
                bufferBuilder.vertex(data.matrix, half, half, 0).texture(1.0F, 1.0F).color(col2);
                bufferBuilder.vertex(data.matrix, half, -half, 0).texture(1.0F, 0.0F).color(col3);
                bufferBuilder.vertex(data.matrix, -half, -half, 0).texture(0.0F, 0.0F).color(col4);
            } else {
                int baseColor;
                if (data.module != null && data.module.getColorMode().isSelected("Sync")) {
                    baseColor = ColorUtil.getClientColor();
                } else if (data.module != null) {
                    int[] colors = data.module.getCustomColors();
                    if (colors != null && colors.length > 0) {
                        baseColor = ParticleColorUtil.getWaveColor(colors, 1.0F, data.colorOffset);
                    } else {
                        baseColor = 0xFFFFFFFF;
                    }
                } else {
                    baseColor = 0xFFFFFFFF;
                }

                int color = ColorUtil.multAlpha(baseColor, alpha);
                bufferBuilder.vertex(data.matrix, -half, half, 0).texture(0.0F, 1.0F).color(color);
                bufferBuilder.vertex(data.matrix, half, half, 0).texture(1.0F, 1.0F).color(color);
                bufferBuilder.vertex(data.matrix, half, -half, 0).texture(1.0F, 0.0F).color(color);
                bufferBuilder.vertex(data.matrix, -half, -half, 0).texture(0.0F, 0.0F).color(color);
            }
            releaseMatrix(data.matrix);
        }

        BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.disableDepthTest();
    }

    private static void renderAmbientTexturedBatch() {
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        AMBIENT_GROUPS.clear();
        while (!AMBIENT_TEXTURED_PARTICLES.isEmpty()) {
            AmbientTexturedParticleData data = AMBIENT_TEXTURED_PARTICLES.poll();
            AMBIENT_GROUPS.computeIfAbsent(data.texture, k -> new ArrayList<>()).add(data);
        }

        AMBIENT_GROUPS.forEach((texture, particles) -> {
            LegacyRenderSystem.setShaderTexture(0, texture);
            BufferBuilder bufferBuilder = Tessellator.getInstance().begin(
                    VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR
            );

            for (AmbientTexturedParticleData data : particles) {
                if (data.useVertexGradient && data.gradientColors != null) {
                    int col1 = ColorUtil.multDark(ParticleColorUtil.getVertexGradientColor(0, data.gradientColors, data.alpha), data.alpha);
                    int col2 = ColorUtil.multDark(ParticleColorUtil.getVertexGradientColor(90, data.gradientColors, data.alpha), data.alpha);
                    int col3 = ColorUtil.multDark(ParticleColorUtil.getVertexGradientColor(180, data.gradientColors, data.alpha), data.alpha);
                    int col4 = ColorUtil.multDark(ParticleColorUtil.getVertexGradientColor(270, data.gradientColors, data.alpha), data.alpha);

                    bufferBuilder.vertex(data.matrix, 0, data.size, 0).texture(0, 1).color(col1);
                    bufferBuilder.vertex(data.matrix, data.size, data.size, 0).texture(1, 1).color(col2);
                    bufferBuilder.vertex(data.matrix, data.size, 0, 0).texture(1, 0).color(col3);
                    bufferBuilder.vertex(data.matrix, 0, 0, 0).texture(0, 0).color(col4);
                } else {
                    int col = ColorUtil.multDark(data.color, data.alpha);
                    bufferBuilder.vertex(data.matrix, 0, data.size, 0).texture(0, 1).color(col);
                    bufferBuilder.vertex(data.matrix, data.size, data.size, 0).texture(1, 1).color(col);
                    bufferBuilder.vertex(data.matrix, data.size, 0, 0).texture(1, 0).color(col);
                    bufferBuilder.vertex(data.matrix, 0, 0, 0).texture(0, 0).color(col);
                }
                releaseMatrix(data.matrix);
            }

            BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());
        });

        LegacyRenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.disableDepthTest();
    }

    private static void renderFireflyBatch() {
        LegacyRenderSystem.setShaderTexture(0, FIREFLY_TEXTURE);
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        BufferBuilder bufferBuilder = Tessellator.getInstance().begin(
                VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR
        );

        while (!FIREFLY_TRAILS.isEmpty()) {
            FireflyTrailData data = FIREFLY_TRAILS.poll();

            bufferBuilder.vertex(data.matrix, 0, -data.size, 0).texture(0f, 1f).color(data.color);
            bufferBuilder.vertex(data.matrix, -data.size, -data.size, 0).texture(1f, 1f).color(data.color);
            bufferBuilder.vertex(data.matrix, -data.size, 0, 0).texture(1f, 0).color(data.color);
            bufferBuilder.vertex(data.matrix, 0, 0, 0).texture(0, 0).color(data.color);
            releaseMatrix(data.matrix);
        }

        BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());

        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.disableDepthTest();
    }

    public static void queueAmbientTexturedParticle(MatrixStack matrices, Identifier texture, float size,
                                                    float alpha, int color, boolean useVertexGradient,
                                                    int[] gradientColors, IParticleModule module) {
        AMBIENT_TEXTURED_PARTICLES.add(new AmbientTexturedParticleData(
                acquireMatrix(matrices.peek().getPositionMatrix()),
                texture, size, alpha, color, useVertexGradient, gradientColors, module
        ));
    }

    private static final Queue<AmbientTexturedParticleData> AMBIENT_TEXTURED_PARTICLES = new ArrayDeque<>();

    private record TexturedParticleData(Matrix4f matrix, Identifier texture, float size, float alpha,
                                        int color, boolean useVertexGradient, int[] gradientColors,
                                        IParticleModule module) {
    }

    private record AmbientTexturedParticleData(Matrix4f matrix, Identifier texture, float size, float alpha,
                                               int color, boolean useVertexGradient, int[] gradientColors,
                                               IParticleModule module) {
    }

    private record CubeParticleData(Matrix4f matrix, float size, float alpha, int color) {
    }

    private record PyramidParticleData(Matrix4f matrix, float size, float alpha, int color) {
    }

    private record TextParticleData(Matrix4f matrix, String text, int color) {
    }

    private record BloomParticleData(Matrix4f matrix, float size, float alpha,
                                     boolean useVertexGradient, int[] gradientColors,
                                     IParticleModule module, int colorOffset) {
    }

    private record FireflyTrailData(Matrix4f matrix, float size, int color) {
    }

    private record BubbleParticleData(Matrix4f matrix, Identifier texture, float scale,
                                      int color1, int color2, int color3, int color4) {
    }

    private record Line3DParticleData(Matrix4f matrix, float size, float alpha, int color) {
    }

    private static void renderLine3DBatch() {
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.depthMask(false);

        BufferBuilder bufferBuilder = Tessellator.getInstance().begin(
                VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR
        );

        while (!LINE_3D_PARTICLES.isEmpty()) {
            Line3DParticleData data = LINE_3D_PARTICLES.poll();
            float r = ((data.color >> 16) & 0xFF) / 255f;
            float g = ((data.color >> 8) & 0xFF) / 255f;
            float b = (data.color & 0xFF) / 255f;
            float a = ((data.color >> 24) & 0xFF) / 255f;
            float half = data.size / 2f;

            bufferBuilder.vertex(data.matrix, -half, 0, 0).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, half, 0, 0).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, 0, -half, 0).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, 0, half, 0).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, 0, 0, -half).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, 0, 0, half).color(r, g, b, a);

            float d = half * 0.7071f;
            bufferBuilder.vertex(data.matrix, -d, -d, -d).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, d, d, d).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, d, -d, -d).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -d, d, d).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -d, d, -d).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, d, -d, d).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, d, d, -d).color(r, g, b, a);
            bufferBuilder.vertex(data.matrix, -d, -d, d).color(r, g, b, a);

            releaseMatrix(data.matrix);
        }

        BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.disableDepthTest();
    }

    private static void renderBubbleBatch() {
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthFunc(GL11.GL_LEQUAL);
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        BUBBLE_GROUPS.clear();
        while (!BUBBLE_PARTICLES.isEmpty()) {
            BubbleParticleData data = BUBBLE_PARTICLES.poll();
            BUBBLE_GROUPS.computeIfAbsent(data.texture, k -> new ArrayList<>()).add(data);
        }

        BUBBLE_GROUPS.forEach((texture, bubbles) -> {
            LegacyRenderSystem.setShaderTexture(0, texture);
            BufferBuilder bufferBuilder = Tessellator.getInstance().begin(
                    VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR
            );

            for (BubbleParticleData data : bubbles) {
                float half = data.scale / 2f;

                bufferBuilder.vertex(data.matrix, -half, half, 0).texture(0, 1).color(data.color1);
                bufferBuilder.vertex(data.matrix, half, half, 0).texture(1, 1).color(data.color2);
                bufferBuilder.vertex(data.matrix, half, -half, 0).texture(1, 0).color(data.color3);
                bufferBuilder.vertex(data.matrix, -half, -half, 0).texture(0, 0).color(data.color4);
                releaseMatrix(data.matrix);
            }

            BufferRenderer.drawWithGlobalProgram(bufferBuilder.end());
        });

        LegacyRenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.depthFunc(GL11.GL_LESS);
        LegacyRenderSystem.disableBlend();
        LegacyRenderSystem.disableDepthTest();
    }
}
