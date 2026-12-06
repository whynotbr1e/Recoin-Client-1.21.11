package ru.recoin.common.util.render.shader;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import ru.recoin.compat.handglass.pipeline.MaskDiffPipeline;
import ru.recoin.compat.handglass.pipeline.KawaseBlurPipeline;
import ru.recoin.common.util.render.pipeline.HandEffectPipeline;
import ru.recoin.common.util.render.pipeline.HandFirePipeline;
import ru.recoin.common.util.render.pipeline.HandMaskSmoothingPipeline;

public class HandEffectRenderer {
    private static final int FIRE_MODE = 19;
    private static final int HAND_GLOW_MODE = 27;

    private static HandEffectRenderer instance;

    private final MinecraftClient client = MinecraftClient.getInstance();
    private final HandFirePipeline fire = new HandFirePipeline();
    private MaskDiffPipeline maskDiff;
    private KawaseBlurPipeline auraBlur;
    private HandEffectPipeline handEffect;
    private HandMaskSmoothingPipeline maskSmoothing;

    private GpuTexture sceneBeforeTexture;
    private GpuTextureView sceneBeforeTextureView;
    private GpuTexture sceneAfterTexture;
    private GpuTextureView sceneAfterTextureView;
    private GpuTexture depthBeforeTexture;
    private GpuTextureView depthBeforeTextureView;
    private GpuTexture maskTexture;
    private GpuTextureView maskTextureView;
    private GpuTexture glowSourceTexture;
    private GpuTextureView glowSourceTextureView;

    private int lastWidth;
    private int lastHeight;
    private boolean capturing;
    private boolean enabled;
    private boolean initialized;

    private int mode;
    private int color1 = 0xFFFFFFFF;
    private int color2 = 0xFF6FA8FF;
    private float intensity = 1.0F;
    private float speed = 1.0F;
    private float glowRadius = 0.04F;
    private float glowDispersion = 5.0F;
    private boolean glowFill = true;

    public HandEffectRenderer() {
        instance = this;
    }

    public static HandEffectRenderer getInstance() {
        if (instance == null) {
            instance = new HandEffectRenderer();
        }
        return instance;
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled && !enabled) {
            capturing = false;
            fire.close();
        }
        this.enabled = enabled;
        if (enabled) {
            ensureInitialized();
        }
    }

    public void setEffect(int mode, int color1, int color2, float intensity, float speed,
                          float glowRadius, float glowDispersion, boolean glowFill) {
        if (this.mode == FIRE_MODE) fire.close();
        this.mode = mode;
        this.color1 = color1;
        this.color2 = color2;
        this.intensity = intensity;
        this.speed = speed;
        this.glowRadius = glowRadius;
        this.glowDispersion = glowDispersion;
        this.glowFill = glowFill;
    }

    public void setFire(int color, int outerColor, float intensity) {
        if (mode != FIRE_MODE) maskSmoothing.stopTemporalHistory();
        mode = FIRE_MODE;
        color1 = color;
        color2 = outerColor;
        this.intensity = intensity;
    }

    public void setHandGlow(int fillColor, int edgeColor, float fillStrength,
                            boolean edgeGlow, float edgeStrength, boolean microOutline) {
        float blurOffset = Math.clamp(edgeStrength * 5.0F, 0.5F, 4.0F);
        setEffect(HAND_GLOW_MODE, fillColor, edgeColor, fillStrength, 1.0F,
                edgeGlow ? blurOffset : 0.0F, microOutline ? 1.0F : 0.0F, edgeGlow);
    }

    private void ensureInitialized() {
        if (initialized) return;

        if (maskDiff != null) maskDiff.close();
        if (auraBlur != null) auraBlur.close();
        if (handEffect != null) handEffect.close();
        if (maskSmoothing != null) maskSmoothing.close();

        maskDiff = new MaskDiffPipeline();
        auraBlur = new KawaseBlurPipeline();
        handEffect = new HandEffectPipeline();
        maskSmoothing = new HandMaskSmoothingPipeline();
        lastWidth = 0;
        lastHeight = 0;
        initialized = true;
    }

    private void ensureTextures(int width, int height) {
        if (width == lastWidth && height == lastHeight && sceneBeforeTexture != null) return;

        cleanupTextures();

        sceneBeforeTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:hand_effect_scene_before",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                TextureFormat.RGBA8, width, height, 1, 1
        );
        sceneBeforeTextureView = RenderSystem.getDevice().createTextureView(sceneBeforeTexture);

        sceneAfterTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:hand_effect_scene_after",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                TextureFormat.RGBA8, width, height, 1, 1
        );
        sceneAfterTextureView = RenderSystem.getDevice().createTextureView(sceneAfterTexture);

        depthBeforeTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:hand_effect_depth_before",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                TextureFormat.DEPTH32, width, height, 1, 1
        );
        depthBeforeTextureView = RenderSystem.getDevice().createTextureView(depthBeforeTexture);

        maskTexture = RenderSystem.getDevice().createTexture(
                () -> "recoin:hand_effect_mask",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                TextureFormat.RGBA8, width, height, 1, 1
        );
        maskTextureView = RenderSystem.getDevice().createTextureView(maskTexture);

        lastWidth = width;
        lastHeight = height;
    }

    public void captureBeforeHands() {
        capturing = false;
        if (!enabled) return;
        ensureInitialized();

        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachment() == null) return;

        int width = fb.textureWidth;
        int height = fb.textureHeight;
        ensureTextures(width, height);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), sceneBeforeTexture, 0, 0, 0, 0, 0, width, height);
        if (fb.getDepthAttachment() != null) {
            encoder.copyTextureToTexture(fb.getDepthAttachment(), depthBeforeTexture, 0, 0, 0, 0, 0, width, height);
        }
        capturing = true;
    }

    public void captureAfterHands() {
        if (!enabled || !capturing) return;

        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachmentView() == null
                || fb.textureWidth != lastWidth || fb.textureHeight != lastHeight) {
            capturing = false;
            return;
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), sceneAfterTexture, 0, 0, 0, 0, 0, lastWidth, lastHeight);
        maskDiff.createMask(maskTextureView, sceneBeforeTextureView, sceneAfterTextureView,
                depthBeforeTextureView, fb.getDepthAttachmentView(), lastWidth, lastHeight);
        if (mode == 26) {
            if (glowSourceTexture == null) {
                glowSourceTexture = RenderSystem.getDevice().createTexture(
                        () -> "recoin:hand_effect_glow_source",
                        GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                        TextureFormat.RGBA8, lastWidth, lastHeight, 1, 1);
                glowSourceTextureView = RenderSystem.getDevice().createTextureView(glowSourceTexture);
            }
            maskDiff.createMask(glowSourceTextureView, sceneBeforeTextureView, sceneAfterTextureView,
                    depthBeforeTextureView, fb.getDepthAttachmentView(), lastWidth, lastHeight, true);
        }
    }

    public void renderEffect() {
        if (!enabled || !capturing) return;

        Framebuffer fb = client.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null) {
            capturing = false;
            return;
        }

        if (mode == FIRE_MODE) {
            capturing = false;
            fire.draw(fb.getColorAttachmentView(), maskTextureView, lastWidth, lastHeight, color1, color2, intensity);
            return;
        }

        if (mode == HAND_GLOW_MODE) {
            capturing = false;
            maskSmoothing.stopTemporalHistory();
            GpuTextureView edgeView = glowFill
                    ? auraBlur.blurOutline(maskTexture, maskTextureView, lastWidth, lastHeight, glowRadius)
                    : maskTextureView;
            handEffect.composite(fb.getColorAttachmentView(), sceneBeforeTextureView, sceneAfterTextureView,
                    maskTextureView, edgeView, lastWidth, lastHeight, mode, color1, color2,
                    intensity, speed, glowRadius, glowDispersion, glowFill);
            return;
        }

        int blurIterations = Math.max(2, Math.min(4, Math.round(glowDispersion * 0.45F)));
        float blurOffset = Math.max(1.0F, glowRadius * 90.0F);
        boolean itemGlowMode = mode == 26;
        GpuTextureView glowView = auraBlur.blur(itemGlowMode ? glowSourceTexture : maskTexture,
                itemGlowMode ? glowSourceTextureView : maskTextureView,
                lastWidth, lastHeight, blurIterations, blurOffset);
        if (glowView == null) {
            capturing = false;
            return;
        }

        GpuTextureView compositeMaskView = maskTextureView;
        GpuTextureView compositeGlowView = glowView;
        boolean balatroMode = mode == 10;
        if (mode == 16) {
            GpuTextureView temporalGlow = maskSmoothing.smoothTemporal(
                    glowView, lastWidth, lastHeight, 2.65F, 0.94F);
            if (temporalGlow != null) {
                compositeGlowView = temporalGlow;
            }
        } else {
            maskSmoothing.stopTemporalHistory();
            if (balatroMode) {
                GpuTextureView spatialMask = maskSmoothing.smoothSpatial(
                        maskTextureView, lastWidth, lastHeight, 1.35F);
                if (spatialMask != null) {
                    compositeMaskView = spatialMask;
                }
            }
        }

        handEffect.composite(fb.getColorAttachmentView(), sceneBeforeTextureView,
                sceneAfterTextureView, compositeMaskView, compositeGlowView,
                lastWidth, lastHeight, mode, color1, color2, intensity, speed,
                glowRadius, glowDispersion, glowFill);

        capturing = false;
    }

    public void invalidate() {
        cleanupTextures();
        fire.close();
        if (maskDiff != null) maskDiff.close();
        if (auraBlur != null) auraBlur.close();
        if (handEffect != null) handEffect.close();
        if (maskSmoothing != null) maskSmoothing.close();
        maskDiff = null;
        auraBlur = null;
        handEffect = null;
        maskSmoothing = null;
        lastWidth = 0;
        lastHeight = 0;
        initialized = false;
        capturing = false;
    }

    public void close() {
        cleanupTextures();
        fire.close();
        if (maskDiff != null) {
            maskDiff.close();
            maskDiff = null;
        }
        if (auraBlur != null) {
            auraBlur.close();
            auraBlur = null;
        }
        if (handEffect != null) {
            handEffect.close();
            handEffect = null;
        }
        if (maskSmoothing != null) {
            maskSmoothing.close();
            maskSmoothing = null;
        }
        initialized = false;
    }

    private void cleanupTextures() {
        if (glowSourceTextureView != null) {
            glowSourceTextureView.close();
            glowSourceTextureView = null;
        }
        if (glowSourceTexture != null) {
            glowSourceTexture.close();
            glowSourceTexture = null;
        }
        if (sceneBeforeTextureView != null) {
            sceneBeforeTextureView.close();
            sceneBeforeTextureView = null;
        }
        if (sceneBeforeTexture != null) {
            sceneBeforeTexture.close();
            sceneBeforeTexture = null;
        }
        if (sceneAfterTextureView != null) {
            sceneAfterTextureView.close();
            sceneAfterTextureView = null;
        }
        if (sceneAfterTexture != null) {
            sceneAfterTexture.close();
            sceneAfterTexture = null;
        }
        if (depthBeforeTextureView != null) {
            depthBeforeTextureView.close();
            depthBeforeTextureView = null;
        }
        if (depthBeforeTexture != null) {
            depthBeforeTexture.close();
            depthBeforeTexture = null;
        }
        if (maskTextureView != null) {
            maskTextureView.close();
            maskTextureView = null;
        }
        if (maskTexture != null) {
            maskTexture.close();
            maskTexture = null;
        }
    }
}
