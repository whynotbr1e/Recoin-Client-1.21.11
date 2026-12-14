package ru.recoin.api.system.font;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public class FontAtlas {
    private static final Logger LOGGER = LoggerFactory.getLogger("recoin/FontAtlas");
    private static final float ATLAS_INSET = 1.0F;

    private final Identifier jsonId;
    private final Identifier textureId;
    private final Int2ObjectOpenHashMap<MsdfGlyph> glyphs = new Int2ObjectOpenHashMap<>();
    private final MsdfGlyph[] asciiGlyphs = new MsdfGlyph[128];
    private final MsdfGlyph[] cyrillicGlyphs = new MsdfGlyph[256];
    // Printable ASCII and Cyrillic U+0400..U+045F cover the common menu/chat pairs.
    // Allocate rows only for first characters that actually have kerning.
    private static final int KERNING_ROW_SIZE = 192;
    private float[][] commonKerning;
    private final Long2FloatOpenHashMap kerning = new Long2FloatOpenHashMap();
    private final AtomicBoolean loaded = new AtomicBoolean(false);
    private volatile boolean failed;
    private float atlasWidth = 512;
    private float atlasHeight = 512;
    private float fontSize = 32;
    private float lineHeight = 40;
    private float distanceRange = 4;
    private boolean yOriginBottom = false;

    public FontAtlas(Identifier jsonId, Identifier textureId) {
        this.jsonId = jsonId;
        this.textureId = textureId;
    }

    public void forceLoad() {
        ensureLoaded();
    }

    public void ensureLoaded() {
        if (loaded.get() || failed) return;
        synchronized (this) {
            if (loaded.get() || failed) return;
            doLoad();
            if (!loaded.get()) failed = true;
        }
    }

    private void doLoad() {
        try {
            InputStream inputStream = null;
            Optional<Resource> resource = MinecraftClient.getInstance().getResourceManager().getResource(jsonId);
            if (resource.isPresent()) {
                inputStream = resource.get().getInputStream();
            } else {
                String path = "/assets/" + jsonId.getNamespace() + "/" + jsonId.getPath();
                inputStream = FontAtlas.class.getResourceAsStream(path);
            }
            if (inputStream == null) {
                LOGGER.warn("Font JSON not found: {}", jsonId);
                return;
            }

            try (InputStream is = inputStream;
                 InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                parseJson(JsonParser.parseReader(reader).getAsJsonObject());
                loaded.set(true);
            }
        } catch (Exception exception) {
            LOGGER.error("Failed to load font: {}", jsonId, exception);
        }
    }

    private void parseJson(JsonObject root) {
        float emSize = 1.0F;
        if (root.has("atlas")) {
            JsonObject atlas = root.getAsJsonObject("atlas");
            atlasWidth = getFloat(atlas, "width", 512);
            atlasHeight = getFloat(atlas, "height", 512);
            fontSize = getFloat(atlas, "size", 32);
            distanceRange = getFloat(atlas, "distanceRange", 4);
            if (atlas.has("yOrigin")) {
                yOriginBottom = atlas.get("yOrigin").getAsString().equalsIgnoreCase("bottom");
            }
        }

        if (root.has("metrics")) {
            JsonObject metrics = root.getAsJsonObject("metrics");
            emSize = getFloat(metrics, "emSize", 1.0F);
            lineHeight = getFloat(metrics, "lineHeight", 1.2F) * fontSize;
        }

        if (root.has("glyphs")) {
            JsonArray glyphsArray = root.getAsJsonArray("glyphs");
            for (JsonElement element : glyphsArray) {
                parseGlyph(element.getAsJsonObject(), emSize);
            }
        }

        if (root.has("kerning")) {
            for (JsonElement element : root.getAsJsonArray("kerning")) {
                JsonObject pair = element.getAsJsonObject();
                if (!pair.has("unicode1") || !pair.has("unicode2")) continue;
                float advance = getFloat(pair, "advance", 0) * fontSize / emSize;
                if (advance != 0) {
                    int first = pair.get("unicode1").getAsInt();
                    int second = pair.get("unicode2").getAsInt();
                    int row = kerningIndex(first), column = kerningIndex(second);
                    if (row >= 0 && column >= 0) {
                        if (commonKerning == null) commonKerning = new float[KERNING_ROW_SIZE][];
                        if (commonKerning[row] == null) commonKerning[row] = new float[KERNING_ROW_SIZE];
                        commonKerning[row][column] = advance;
                    } else {
                        kerning.put(kerningKey(first, second), advance);
                    }
                }
            }
        }
    }

    private static int kerningIndex(int codePoint) {
        if (codePoint >= 32 && codePoint < 128) return codePoint - 32;
        return codePoint >= 0x0400 && codePoint < 0x0460 ? 96 + codePoint - 0x0400 : -1;
    }

    private static long kerningKey(int first, int second) {
        return (long) first << 32 | second & 0xFFFFFFFFL;
    }

    float getKerning(int first, int second) {
        if (first < 0) return 0.0F;
        if (commonKerning != null) {
            int row = kerningIndex(first), column = kerningIndex(second);
            if (row >= 0 && column >= 0) {
                float[] advances = commonKerning[row];
                return advances == null ? 0.0F : advances[column];
            }
        }
        return kerning.isEmpty() ? 0.0F : kerning.get(kerningKey(first, second));
    }

    private void parseGlyph(JsonObject glyphJson, float emSize) {
        int unicode = -1;
        if (glyphJson.has("unicode")) {
            unicode = glyphJson.get("unicode").getAsInt();
        } else if (glyphJson.has("char")) {
            String value = glyphJson.get("char").getAsString();
            if (!value.isEmpty()) unicode = value.codePointAt(0);
        } else if (glyphJson.has("id")) {
            unicode = glyphJson.get("id").getAsInt();
        }
        if (unicode < 0) return;

        float advance = getFloat(glyphJson, "advance", 0) * fontSize;
        if (advance == 0) advance = getFloat(glyphJson, "xadvance", 0);

        float x = 0;
        float y = 0;
        float width = 0;
        float height = 0;
        float xOffset = 0;
        float yOffset = 0;

        if (glyphJson.has("atlasBounds")) {
            JsonObject bounds = glyphJson.getAsJsonObject("atlasBounds");
            float left = getFloat(bounds, "left", 0);
            float bottom = getFloat(bounds, "bottom", 0);
            float right = getFloat(bounds, "right", 0);
            float top = getFloat(bounds, "top", 0);
            x = left;
            width = right - left;
            height = top - bottom;
            y = yOriginBottom ? atlasHeight - top : bottom;
        } else if (glyphJson.has("x") && glyphJson.has("y")) {
            x = getFloat(glyphJson, "x", 0);
            y = getFloat(glyphJson, "y", 0);
            width = getFloat(glyphJson, "width", 0);
            height = getFloat(glyphJson, "height", 0);
        }

        if (glyphJson.has("planeBounds")) {
            JsonObject plane = glyphJson.getAsJsonObject("planeBounds");
            float left = getFloat(plane, "left", 0);
            float top = getFloat(plane, "top", 0);
            xOffset = left * fontSize / emSize;
            yOffset = (0.95F - top / emSize) * fontSize;
        } else if (glyphJson.has("xoffset") && glyphJson.has("yoffset")) {
            xOffset = getFloat(glyphJson, "xoffset", 0);
            yOffset = getFloat(glyphJson, "yoffset", 0);
        }

        if (width > ATLAS_INSET * 4.0F && height > ATLAS_INSET * 4.0F) {
            x += ATLAS_INSET;
            y += ATLAS_INSET;
            width -= ATLAS_INSET * 2.0F;
            height -= ATLAS_INSET * 2.0F;
            xOffset += ATLAS_INSET;
            yOffset += ATLAS_INSET;
        }

        MsdfGlyph msdfGlyph = new MsdfGlyph(unicode, x, y, width, height, xOffset, yOffset, advance, atlasWidth, atlasHeight);
        glyphs.put(unicode, msdfGlyph);
        if (unicode >= 0 && unicode < 128) {
            asciiGlyphs[unicode] = msdfGlyph;
        } else if (unicode >= 0x0400 && unicode < 0x0500) {
            cyrillicGlyphs[unicode - 0x0400] = msdfGlyph;
        }
    }

    private float getFloat(JsonObject object, String key, float fallback) {
        return object.has(key) ? object.get(key).getAsFloat() : fallback;
    }

    MsdfGlyph getGlyph(int codePoint) {
        if (codePoint >= 0 && codePoint < 128) {
            return asciiGlyphs[codePoint];
        }
        if (codePoint >= 0x0400 && codePoint < 0x0500) {
            return cyrillicGlyphs[codePoint - 0x0400];
        }
        return glyphs.get(codePoint);
    }

    boolean hasGlyph(int codePoint) {
        ensureLoaded();
        if (codePoint >= 0 && codePoint < 128) {
            return asciiGlyphs[codePoint] != null;
        }
        if (codePoint >= 0x0400 && codePoint < 0x0500) {
            return cyrillicGlyphs[codePoint - 0x0400] != null;
        }
        return glyphs.containsKey(codePoint);
    }

    public Identifier getTextureId() {
        return textureId;
    }

    public float getFontSize() {
        return fontSize;
    }

    public float getLineHeight() {
        return lineHeight;
    }

    public float getAtlasWidth() {
        return atlasWidth;
    }

    public float getAtlasHeight() {
        return atlasHeight;
    }

    public float getDistanceRange() {
        return distanceRange;
    }

    public int getGlyphCount() {
        return glyphs.size();
    }
}
