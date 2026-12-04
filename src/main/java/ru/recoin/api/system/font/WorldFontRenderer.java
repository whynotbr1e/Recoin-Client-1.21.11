package ru.recoin.api.system.font;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import ru.recoin.common.util.logger.LoggerUtil;

import java.io.InputStream;
import java.util.Optional;

public final class WorldFontRenderer {
    private static final Identifier TEXTURE_ID = Identifier.of("recoin", "font/world_inter_bold");

    private final FontAtlas atlas;
    private RenderLayer layer;
    private boolean failed;

    public WorldFontRenderer(Fonts.Type type) {
        this.atlas = Fonts.getAtlas(type.getType());
    }

    public float width(String text, float size) {
        atlas.ensureLoaded();
        float scale = size / atlas.getFontSize();
        float width = 0.0F;
        int previous = -1;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            MsdfGlyph glyph = glyph(codePoint);
            if (glyph == null) {
                width += size * 0.5F;
                previous = -1;
                continue;
            }
            width += (atlas.getKerning(previous, codePoint) + glyph.xAdvance) * scale;
            previous = codePoint;
        }
        return width;
    }

    public void draw(Matrix4f matrix, VertexConsumerProvider buffers, String text, float x, float y, float z,
                     float size, int color, int light) {
        RenderLayer renderLayer = layer();
        if (renderLayer == null) return;
        VertexConsumer consumer = buffers.getBuffer(renderLayer);
        float scale = size / atlas.getFontSize();
        float cursor = x;
        int previous = -1;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            MsdfGlyph glyph = glyph(codePoint);
            if (glyph == null) {
                cursor += size * 0.5F;
                previous = -1;
                continue;
            }
            cursor += atlas.getKerning(previous, codePoint) * scale;
            previous = codePoint;
            if (glyph.width > 0 && glyph.height > 0) {
                float left = cursor + glyph.xOffset * scale;
                float top = y + glyph.yOffset * scale;
                float right = left + glyph.width * scale;
                float bottom = top + glyph.height * scale;
                consumer.vertex(matrix, left, top, z).color(color).texture(glyph.u0, glyph.v0).light(light);
                consumer.vertex(matrix, left, bottom, z).color(color).texture(glyph.u0, glyph.v1).light(light);
                consumer.vertex(matrix, right, bottom, z).color(color).texture(glyph.u1, glyph.v1).light(light);
                consumer.vertex(matrix, right, top, z).color(color).texture(glyph.u1, glyph.v0).light(light);
            }
            cursor += glyph.xAdvance * scale;
        }
    }

    private MsdfGlyph glyph(int codePoint) {
        MsdfGlyph glyph = atlas.getGlyph(codePoint);
        return glyph != null ? glyph : atlas.getGlyph('?');
    }

    private RenderLayer layer() {
        if (layer != null || failed) return layer;
        atlas.ensureLoaded();
        Identifier source = atlas.getTextureId();
        MinecraftClient client = MinecraftClient.getInstance();
        try {
            Optional<Resource> resource = client.getResourceManager().getResource(source);
            InputStream stream = resource.isPresent() ? resource.get().getInputStream()
                    : WorldFontRenderer.class.getResourceAsStream("/assets/" + source.getNamespace() + "/" + source.getPath());
            if (stream == null) throw new IllegalStateException("Missing font atlas " + source);
            try (InputStream input = stream; NativeImage msdf = NativeImage.read(input)) {
                NativeImage coverage = bakeCoverage(msdf);
                client.getTextureManager().registerTexture(TEXTURE_ID, new LinearTexture(coverage));
            }
            layer = RenderLayers.text(TEXTURE_ID);
        } catch (Exception exception) {
            failed = true;
            LoggerUtil.error("Unable to build world font texture", exception);
        }
        return layer;
    }

    private NativeImage bakeCoverage(NativeImage msdf) {
        int width = msdf.getWidth();
        int height = msdf.getHeight();
        NativeImage coverage = new NativeImage(width, height, false);
        float softness = 0.6F / Math.max(1.0F, atlas.getDistanceRange());
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = msdf.getColorArgb(x, y);
                float red = (argb >> 16 & 0xFF) / 255.0F;
                float green = (argb >> 8 & 0xFF) / 255.0F;
                float blue = (argb & 0xFF) / 255.0F;
                float median = Math.max(Math.min(red, green), Math.min(Math.max(red, green), blue));
                float t = Math.min(1.0F, Math.max(0.0F, (median - 0.5F + softness) / (softness * 2.0F)));
                int alpha = Math.round(t * t * (3.0F - 2.0F * t) * 255.0F);
                coverage.setColorArgb(x, y, alpha << 24 | 0x00FFFFFF);
            }
        }
        return coverage;
    }

    private static final class LinearTexture extends NativeImageBackedTexture {
        private LinearTexture(NativeImage image) {
            super(() -> "recoin world font", image);
            sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        }
    }
}
