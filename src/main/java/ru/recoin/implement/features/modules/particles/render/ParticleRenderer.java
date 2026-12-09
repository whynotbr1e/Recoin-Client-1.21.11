package ru.recoin.implement.features.modules.particles.render;

import ru.recoin.api.feature.module.IParticleModule;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.particle.ParticleColorUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

import java.awt.*;

public class ParticleRenderer {
    private static final Identifier GLOW_TEXTURE = Identifier.of("recoin", "textures/bloom.png");
    private static final float WIDE_HALO = 1.6F;
    private static final float WIDE_ALPHA = 0.09F;
    private static final float TIGHT_HALO = 1.1F;
    private static final float TIGHT_ALPHA = 0.25F;
    private static final Identifier STAR_TEXTURE = Identifier.of("recoin", "textures/particles/star.png");
    private static final Identifier HEART_TEXTURE = Identifier.of("recoin", "textures/particles/heart.png");
    private static final Identifier FIREFLY_TEXTURE = Identifier.of("recoin", "textures/particles/firefly.png");
    private static final Identifier BLINK_TEXTURE = Identifier.of("recoin", "textures/particles/blink.png");
    private static final Identifier CORON_TEXTURE = Identifier.of("recoin", "textures/particles/coron.png");
    private static final Identifier DOLLAR_TEXTURE = Identifier.of("recoin", "textures/particles/dollar.png");
    private static final Identifier FLAME_TEXTURE = Identifier.of("recoin", "textures/particles/flame.png");
    private static final Identifier SNOWFLAKE_TEXTURE = Identifier.of("recoin", "textures/particles/snowflake.png");
    private static final Identifier VIRUS_TEXTURE = Identifier.of("recoin", "textures/particles/virus.png");
    private static final Identifier SWORD_TEXTURE = Identifier.of("recoin", "textures/vanilla/sword.png");
    private static final java.util.concurrent.ConcurrentHashMap<Float, String> HEALTH_TEXT = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile java.util.Locale healthTextLocale;

    private static String healthText(float health) {
        java.util.Locale locale = java.util.Locale.getDefault(java.util.Locale.Category.FORMAT);
        if (locale != healthTextLocale) {
            HEALTH_TEXT.clear();
            healthTextLocale = locale;
        }
        String cached = HEALTH_TEXT.get(health);
        if (cached != null) return cached;
        String text = String.format("%.1f", health);
        if (HEALTH_TEXT.size() >= 1024) HEALTH_TEXT.clear();
        HEALTH_TEXT.put(health, text);
        return text;
    }

    public static void render(MatrixStack matrices, String mode, float size, float alpha, Color baseColor,
                             String glyphTexture, float health, IParticleModule module, int colorOffset) {
        switch (mode) {
            case "Stars" -> queueLayeredTexturedParticle(matrices, STAR_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Hearts" -> queueLayeredTexturedParticle(matrices, HEART_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Bloom" -> queueLayeredTexturedParticle(matrices, FIREFLY_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Blink" -> queueLayeredTexturedParticle(matrices, BLINK_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Coron" -> queueLayeredTexturedParticle(matrices, CORON_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Dollar" -> queueLayeredTexturedParticle(matrices, DOLLAR_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Flame" -> queueLayeredTexturedParticle(matrices, FLAME_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Snowflake" -> queueLayeredTexturedParticle(matrices, SNOWFLAKE_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Virus" -> queueLayeredTexturedParticle(matrices, VIRUS_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Sword" -> queueLayeredTexturedParticle(matrices, SWORD_TEXTURE, size, alpha, module, baseColor, colorOffset);
            case "Network" -> {
                matrices.push();
                matrices.translate(size / 2, size / 2, 0);
                matrices.pop();
            }
            case "Text" -> {
                String text = healthText(health);
                int textRgb = 0xFF000000 | (health > 0 ? module.getHealColor() : module.getDamageColor());
                int colorWithAlpha = ColorUtil.replAlpha(textRgb, (int) (255 * alpha));
                ParticleBatchRenderer.queueTextParticle(matrices, text, colorWithAlpha);
            }
            case "Cube" -> {
                int color = getColor(alpha, module, baseColor, colorOffset);
                ParticleBatchRenderer.queueCubeParticle(matrices, size, alpha, color);
            }
            case "Pyramid" -> {
                int color = getColor(alpha, module, baseColor, colorOffset);
                ParticleBatchRenderer.queuePyramidParticle(matrices, size, alpha, color);
            }
            case "3D Lines" -> {
                int color = getColor(alpha, module, baseColor, colorOffset);
                ParticleBatchRenderer.queueLine3DParticle(matrices, size, alpha, color);
            }
        }
    }

    private static void queueLayeredTexturedParticle(MatrixStack matrices, Identifier texture, float size, float alpha, IParticleModule module, Color baseColor, int colorOffset) {
        int glowColor = getColor(alpha, module, baseColor, colorOffset);
        float pulse = 0.85F + 0.15F * (float) Math.sin(colorOffset + System.currentTimeMillis() / 1000.0D * 6.0D);
        queueHalo(matrices, size, size * WIDE_HALO * pulse, alpha, ColorUtil.multAlpha(glowColor, WIDE_ALPHA));
        queueHalo(matrices, size, size * TIGHT_HALO * pulse, alpha, ColorUtil.multAlpha(glowColor, TIGHT_ALPHA));
        queueTexturedParticle(matrices, texture, size, alpha, module, baseColor, colorOffset);
    }

    private static void queueHalo(MatrixStack matrices, float size, float haloSize, float alpha, int color) {
        float offset = (size - haloSize) / 2.0F;
        ParticleBatchRenderer.queueTexturedParticle(matrices.peek().getPositionMatrix(), offset, offset, GLOW_TEXTURE,
                haloSize, alpha, color);
    }

    private static void queueTexturedParticle(MatrixStack matrices, Identifier texture, float size, float alpha, IParticleModule module, Color baseColor, int colorOffset) {
        if (module.getColorMode().isSelected("Sync")) {
            int color = ColorUtil.multAlpha(ColorUtil.getClientColor(), alpha);
            ParticleBatchRenderer.queueTexturedParticle(matrices, texture, size, alpha, color, false, null, null);
        } else if (module.getColorMode().isSelected("Vanilla")) {
            int color = ColorUtil.multAlpha(baseColor.getRGB(), alpha);
            ParticleBatchRenderer.queueTexturedParticle(matrices, texture, size, alpha, color, false, null, null);
        } else {
            int[] colors = module.getCustomColors();
            if (colors != null && colors.length > 0) {
                if (module.getColorAnimation().isSelected("Vertex")) {
                    ParticleBatchRenderer.queueTexturedParticle(matrices, texture, size, alpha, 0, true, colors, module);
                } else {
                    int color = ParticleColorUtil.getWaveColor(colors, alpha, colorOffset);
                    ParticleBatchRenderer.queueTexturedParticle(matrices, texture, size, alpha, color, false, null, null);
                }
            } else {
                int color = ColorUtil.multAlpha(0xFFFFFFFF, alpha);
                ParticleBatchRenderer.queueTexturedParticle(matrices, texture, size, alpha, color, false, null, null);
            }
        }
    }

    private static int getColor(float alpha, IParticleModule module, Color baseColor, int colorOffset) {
        if (module.getColorMode().isSelected("Sync")) {
            return ColorUtil.multAlpha(ColorUtil.getClientColor(), alpha);
        } else if (module.getColorMode().isSelected("Vanilla")) {
            return ColorUtil.multAlpha(baseColor.getRGB(), alpha);
        } else {
            int[] colors = module.getCustomColors();
            if (colors != null && colors.length > 0) {
                if (module.getColorAnimation().isSelected("Wave")) {
                    return ParticleColorUtil.getWaveColor(colors, alpha, colorOffset);
                } else {
                    return ParticleColorUtil.getVertexGradientColor(colorOffset, colors, alpha);
                }
            } else {
                return ColorUtil.multAlpha(0xFFFFFFFF, alpha);
            }
        }
    }

    public static void drawCenteredBloom(MatrixStack matrices, float size, float alpha, IParticleModule module, Color baseColor, int colorOffset) {
        queueBloomEffect(matrices, size, alpha, module, baseColor, colorOffset);
    }

    public static void drawCubeBloom(MatrixStack matrices, float size, float alpha, IParticleModule module, Color baseColor, int colorOffset) {
        drawCenteredBloom(matrices, size * 4.2f, alpha, module, baseColor, colorOffset);
    }

    public static void drawPyramidBloom(MatrixStack matrices, float size, float alpha, IParticleModule module, Color baseColor, int colorOffset) {
        drawCenteredBloom(matrices, size * 4.2f, alpha, module, baseColor, colorOffset);
    }

    private static void queueBloomEffect(MatrixStack matrices, float size, float alpha, IParticleModule module, Color baseColor, int colorOffset) {
        if (module.getColorMode().isSelected("Custom")) {
            int[] colors = module.getCustomColors();
            if (colors != null && colors.length > 0 && module.getColorAnimation().isSelected("Vertex")) {
                ParticleBatchRenderer.queueBloomParticle(matrices, size, alpha, true, colors, module, colorOffset);
                return;
            }
        }
        if (module.getColorMode().isSelected("Vanilla")) {
            int[] vanillaColor = new int[]{baseColor.getRGB()};
            ParticleBatchRenderer.queueBloomParticle(matrices, size, alpha, true, vanillaColor, module, colorOffset);
        } else {
            ParticleBatchRenderer.queueBloomParticle(matrices, size, alpha, false, null, module, colorOffset);
        }
    }
}
