package celestial.render;

import celestial.CelestialClient;
import celestial.core.ColorHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

public final class Render2D {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private Render2D() {}

    public static void roundedRect(MatrixStack matrices, float x, float y, float w, float h, float radius, int color) {
        roundedGradientCorners(matrices, x, y, w, h, radius, radius, radius, radius, color, color, color, color);
    }

    public static void roundedGradient(MatrixStack matrices, float x, float y, float w, float h, float radius,
                                       int cTL, int cBL, int cTR, int cBR) {
        roundedGradientCorners(matrices, x, y, w, h, radius, radius, radius, radius, cTL, cBL, cTR, cBR);
    }

    public static void roundedGradientCorners(MatrixStack matrices, float x, float y, float w, float h,
                                              float rTL, float rTR, float rBL, float rBR,
                                              int cTL, int cBL, int cTR, int cBR) {
        if (w <= 0 || h <= 0) return;
        float maxR = Math.min(w, h) * 0.5f;
        if (!CelestialClient.INSTANCE.shaderManager.drawRoundedGradientRect(
                x, y, w, h,
                Math.min(rTL, maxR), Math.min(rTR, maxR), Math.min(rBL, maxR), Math.min(rBR, maxR),
                cTL, cBL, cTR, cBR)) {
            DrawableHelper.fill(matrices, (int) x, (int) y, (int) (x + w), (int) (y + h), cTL);
        }
    }

    public static void glowRect(MatrixStack matrices, float x, float y, float w, float h, float radius, float spread, int c1, int c2) {
        int g1 = ColorHelper.withAlpha(c1, 155);
        int g2 = ColorHelper.withAlpha(c2, 155);
        if (CelestialClient.INSTANCE.shaderManager.drawGlowRect(x, y, w, h, radius, spread, g1, g2, g2, g1)) {
            return;
        }
        int layers = 4;
        for (int i = layers; i >= 1; i--) {
            float t = i / (float) layers;
            float expand = spread * t;
            int alpha = (int) (34 * (1f - t * 0.72f));
            roundedGradientCorners(matrices,
                    x - expand, y - expand, w + expand * 2f, h + expand * 2f,
                    radius + expand * 0.6f, radius + expand * 0.6f, radius + expand * 0.6f, radius + expand * 0.6f,
                    ColorHelper.withAlpha(c1, alpha), ColorHelper.withAlpha(c2, alpha),
                    ColorHelper.withAlpha(c2, alpha), ColorHelper.withAlpha(c1, alpha));
        }
    }

    public static void outlineGradient(MatrixStack matrices, float x, float y, float w, float h, float radius, float thickness, int c1, int c2) {
        CelestialClient.INSTANCE.shaderManager.drawOutlineGradient(x, y, w, h, radius, thickness, c1, c2, c2, c1);
    }

    public static void celestialPanel(MatrixStack matrices, float x, float y, float w, float headerH, float bodyH,
                                      float radius, String title) {
        int p = CelestialClient.INSTANCE.themeManager.primary();
        int s = CelestialClient.INSTANCE.themeManager.secondary();
        float totalH = headerH + bodyH;
        // Soft theme outer glow
        glowRect(matrices, x, y, w, totalH, radius, 6f, p, s);
        // Header gradient (rounded top only)
        roundedGradientCorners(matrices, x, y, w, headerH, radius, radius, 0f, 0f, p, p, s, s);
        // Dark body (rounded bottom only)
        roundedGradientCorners(matrices, x, y + headerH, w, bodyH, 0f, 0f, radius, radius,
                0xE614121C, 0xE614121C, 0xE614121C, 0xE614121C);
        // Centered bold Montserrat title
        FontManager.bold9().drawCenteredShadow(matrices, title, x + w * 0.5f,
                y + (headerH - FontManager.bold9().getHeight()) * 0.5f, 0xFFFFFFFF);
    }

    public static void playerHead(MatrixStack matrices, LivingEntity entity, float x, float y, float size) {
        Identifier skin = DefaultSkinHelper.getTexture();
        if (entity instanceof AbstractClientPlayerEntity) {
            skin = ((AbstractClientPlayerEntity) entity).getSkinTexture();
        }
        float hurt = entity != null ? Math.min(1f, entity.hurtTime / 10.0f) : 0f;
        if (CelestialClient.INSTANCE.shaderManager.drawTargetHead(skin, x, y, size, 2.5f, hurt, 1.0f)) {
            return;
        }
        mc.getTextureManager().bindTexture(skin);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f(1f, 1f, 1f, 1f);
        DrawableHelper.drawTexture(matrices, (int) x, (int) y, (int) size, (int) size, 8f, 8f, 8, 8, 64, 64);
        DrawableHelper.drawTexture(matrices, (int) x, (int) y, (int) size, (int) size, 40f, 8f, 8, 8, 64, 64);
        RenderSystem.disableBlend();
    }

    public static void roundedOutline(MatrixStack matrices, float x, float y, float w, float h, float radius, float thickness, int color) {
        if (w <= 0 || h <= 0) return;
        int ix = (int) x, iy = (int) y, iw = (int) w, ih = (int) h;
        int t = Math.max(1, (int) thickness);
        DrawableHelper.fill(matrices, ix, iy, ix + iw, iy + t, color);
        DrawableHelper.fill(matrices, ix, iy + ih - t, ix + iw, iy + ih, color);
        DrawableHelper.fill(matrices, ix, iy, ix + t, iy + ih, color);
        DrawableHelper.fill(matrices, ix + iw - t, iy, ix + iw, iy + ih, color);
    }

    public static void rect(MatrixStack matrices, float x, float y, float w, float h, int color) {
        DrawableHelper.fill(matrices, (int) x, (int) y, (int) (x + w), (int) (y + h), color);
    }

    public static void circle(MatrixStack matrices, float cx, float cy, float radius, int color) {
        roundedRect(matrices, cx - radius, cy - radius, radius * 2f, radius * 2f, radius, color);
    }

    public static void texture(MatrixStack matrices, Identifier id, float x, float y, float w, float h, int tint) {
        mc.getTextureManager().bindTexture(id);
        float[] c = ColorHelper.toRgbaFloats(tint);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f(c[0], c[1], c[2], c[3]);
        DrawableHelper.drawTexture(matrices, (int) x, (int) y, 0, 0, (int) w, (int) h, (int) w, (int) h);
        RenderSystem.color4f(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    public static void text(MatrixStack matrices, String text, float x, float y, int color, float scale) {
        if (text == null || text.isEmpty()) return;
        FontRenderer fr = scale >= 0.85f ? FontManager.regular8() : FontManager.regular7();
        if (fr.isReady()) {
            fr.draw(matrices, text, x, y, color);
            return;
        }
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.scale(scale, scale, 1f);
        mc.textRenderer.draw(matrices, text, 0, 0, color);
        matrices.pop();
    }

    public static void textShadow(MatrixStack matrices, String text, float x, float y, int color, float scale) {
        if (text == null || text.isEmpty()) return;
        FontRenderer fr = scale >= 0.92f ? FontManager.bold9() : (scale >= 0.8f ? FontManager.bold8() : FontManager.regular7());
        if (fr.isReady()) {
            fr.drawShadow(matrices, text, x, y, color);
            return;
        }
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.scale(scale, scale, 1f);
        mc.textRenderer.drawWithShadow(matrices, text, 0, 0, color);
        matrices.pop();
    }

    public static float textWidth(String text, float scale) {
        if (text == null || text.isEmpty()) return 0;
        FontRenderer fr = scale >= 0.92f ? FontManager.bold9() : (scale >= 0.8f ? FontManager.bold8() : FontManager.regular7());
        if (fr.isReady()) return fr.getWidth(text);
        return mc.textRenderer.getWidth(text) * scale;
    }

    public static float textHeight(float scale) {
        FontRenderer fr = scale >= 0.92f ? FontManager.bold9() : (scale >= 0.8f ? FontManager.bold8() : FontManager.regular7());
        if (fr.isReady()) return fr.getHeight();
        return mc.textRenderer.fontHeight * scale;
    }

    public static void startScissor(float x, float y, float w, float h) {
        double scale = mc.getWindow().getScaleFactor();
        int fbH = mc.getWindow().getFramebufferHeight();
        int sx = (int) Math.floor(x * scale);
        int sy = (int) Math.floor(fbH - (y + h) * scale);
        int sw = Math.max(0, (int) Math.ceil(w * scale));
        int sh = Math.max(0, (int) Math.ceil(h * scale));
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(sx, sy, sw, sh);
    }

    public static void endScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    public static boolean hovered(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
