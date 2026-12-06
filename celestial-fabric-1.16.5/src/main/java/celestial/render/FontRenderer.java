package celestial.render;

import celestial.core.ColorHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class FontRenderer {
    private static final int ATLAS_SIZE = 1024;
    private static final float OVERSAMPLE = 2.0f;
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);

    private final float logicalSize;
    private final Map<Character, Glyph> glyphs = new HashMap<>();
    private Identifier atlasId;
    private float lineHeight;
    private boolean ready;

    public FontRenderer(String resourcePath, float logicalSize, int style) {
        this.logicalSize = logicalSize;
        this.lineHeight = logicalSize;
        try {
            InputStream stream = MinecraftClient.getInstance().getResourceManager()
                    .getResource(new Identifier("minecraft", resourcePath)).getInputStream();
            Font base = Font.createFont(Font.TRUETYPE_FONT, stream);
            Font font = base.deriveFont(style, logicalSize * OVERSAMPLE);
            buildAtlas(font);
            ready = atlasId != null;
        } catch (Throwable ignored) {
            ready = false;
        }
    }

    private void buildAtlas(Font font) {
        BufferedImage img = new BufferedImage(ATLAS_SIZE, ATLAS_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setFont(font);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(new Color(255, 255, 255, 0));
        g.fillRect(0, 0, ATLAS_SIZE, ATLAS_SIZE);
        g.setColor(Color.WHITE);

        FontMetrics fm = g.getFontMetrics();
        int ascent = fm.getAscent();
        int cellH = fm.getHeight() + 4;
        this.lineHeight = fm.getHeight() / OVERSAMPLE;

        StringBuilder chars = new StringBuilder();
        for (char c = 32; c <= 126; c++) chars.append(c);
        for (char c = 0x0400; c <= 0x045F; c++) chars.append(c);
        chars.append("»«•✓▲▼…—–°");

        int x = 2;
        int y = 2;
        for (int i = 0; i < chars.length(); i++) {
            char c = chars.charAt(i);
            int w = Math.max(1, fm.charWidth(c));
            int padW = w + 6;
            if (x + padW >= ATLAS_SIZE) {
                x = 2;
                y += cellH;
                if (y + cellH >= ATLAS_SIZE) break;
            }
            g.drawString(String.valueOf(c), x + 1, y + ascent);
            glyphs.put(c, new Glyph(
                    (x + 1) / (float) ATLAS_SIZE,
                    y / (float) ATLAS_SIZE,
                    (x + 1 + w) / (float) ATLAS_SIZE,
                    (y + fm.getHeight()) / (float) ATLAS_SIZE,
                    w / OVERSAMPLE,
                    fm.getHeight() / OVERSAMPLE
            ));
            x += padW;
        }
        g.dispose();

        NativeImage nativeImg = new NativeImage(NativeImage.Format.ABGR, ATLAS_SIZE, ATLAS_SIZE, false);
        for (int py = 0; py < ATLAS_SIZE; py++) {
            for (int px = 0; px < ATLAS_SIZE; px++) {
                int argb = img.getRGB(px, py);
                int a = (argb >>> 24) & 0xFF;
                int abgr = (a << 24) | 0x00FFFFFF;
                nativeImg.setPixelColor(px, py, abgr);
            }
        }
        NativeImageBackedTexture tex = new NativeImageBackedTexture(nativeImg);
        tex.setFilter(true, false);
        atlasId = MinecraftClient.getInstance().getTextureManager()
                .registerDynamicTexture("celestial_font_" + NEXT_ID.getAndIncrement(), tex);
    }

    public boolean isReady() {
        return ready;
    }

    public float getHeight() {
        return lineHeight;
    }

    public float getWidth(String text) {
        if (text == null || text.isEmpty()) return 0f;
        if (!ready) return MinecraftClient.getInstance().textRenderer.getWidth(text) * (logicalSize / 9f);
        float w = 0f;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                i++;
                continue;
            }
            Glyph gl = glyphs.get(c);
            if (gl != null) w += gl.width;
            else w += logicalSize * 0.45f;
        }
        return w;
    }

    public void drawShadow(MatrixStack matrices, String text, float x, float y, int color) {
        int shadowAlpha = (int) (ColorHelper.alpha(color) * 0.55f);
        draw(matrices, text, x + 0.6f, y + 0.6f, ColorHelper.rgba(0, 0, 0, shadowAlpha));
        draw(matrices, text, x, y, color);
    }

    public void drawCenteredShadow(MatrixStack matrices, String text, float centerX, float y, int color) {
        drawShadow(matrices, text, centerX - getWidth(text) * 0.5f, y, color);
    }

    public void draw(MatrixStack matrices, String text, float x, float y, int color) {
        if (text == null || text.isEmpty()) return;
        if (!ready) {
            Render2D.text(matrices, text, x, y, color, logicalSize / 9f);
            return;
        }
        float[] c = ColorHelper.toRgbaFloats(color);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableTexture();
        RenderSystem.color4f(1f, 1f, 1f, 1f);
        MinecraftClient.getInstance().getTextureManager().bindTexture(atlasId);

        Matrix4f m = matrices.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR_TEXTURE);

        float curX = x;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '§' && i + 1 < text.length()) {
                i++;
                continue;
            }
            Glyph gl = glyphs.get(ch);
            if (gl == null) {
                curX += logicalSize * 0.45f;
                continue;
            }
            float x0 = curX;
            float y0 = y;
            float x1 = curX + gl.width;
            float y1 = y + gl.height;

            buf.vertex(m, x0, y1, 0).color(c[0], c[1], c[2], c[3]).texture(gl.u0, gl.v1).next();
            buf.vertex(m, x1, y1, 0).color(c[0], c[1], c[2], c[3]).texture(gl.u1, gl.v1).next();
            buf.vertex(m, x1, y0, 0).color(c[0], c[1], c[2], c[3]).texture(gl.u1, gl.v0).next();
            buf.vertex(m, x0, y0, 0).color(c[0], c[1], c[2], c[3]).texture(gl.u0, gl.v0).next();
            curX += gl.width;
        }
        tess.draw();
        RenderSystem.disableBlend();
    }

    private static final class Glyph {
        final float u0, v0, u1, v1, width, height;

        Glyph(float u0, float v0, float u1, float v1, float width, float height) {
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
            this.width = width;
            this.height = height;
        }
    }
}
