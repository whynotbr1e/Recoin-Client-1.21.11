package ru.recoin.api.system.font;

import lombok.Getter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.apache.commons.lang3.mutable.MutableInt;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.events.render.TextFactoryEvent;
import ru.recoin.implement.features.modules.player.NameProtect;
import ru.recoin.implement.screens.menu.MenuScreen;

import java.awt.Font;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class FontRenderer {
    private static final FontPipeline PIPELINE = new FontPipeline();
    private static final Charset WINDOWS_1251 = Charset.forName("windows-1251");
    private static final Map<String, String> TEXT_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, String> PROTECTED_CACHE = new ConcurrentHashMap<>();
    private static volatile long protectedCacheReset;
    private static final Set<Integer> LOGGED_MISSING_GLYPHS = ConcurrentHashMap.newKeySet();
    private static final String[] GLYPH_STRING_CACHE = new String[2048];

    static {
        for (int i = 0; i < GLYPH_STRING_CACHE.length; i++) {
            if (Character.isValidCodePoint(i)) {
                GLYPH_STRING_CACHE[i] = new String(Character.toChars(i));
            }
        }
    }

    public static String getGlyphString(int codePoint) {
        if (codePoint >= 0 && codePoint < GLYPH_STRING_CACHE.length && GLYPH_STRING_CACHE[codePoint] != null) {
            return GLYPH_STRING_CACHE[codePoint];
        }
        return new String(Character.toChars(codePoint));
    }

    private final FontAtlas atlas;
    private final FontAtlas fallbackAtlas;
    private final float size;
    private final boolean disabled;
    private final Map<String, Float> widthCache = new ConcurrentHashMap<>();
    private final Map<String, TextBounds> boundsCache = new ConcurrentHashMap<>();
    private final Map<String, Float> heightCache = new ConcurrentHashMap<>();
    private final Map<String, FontAtlas> atlasCache = new ConcurrentHashMap<>();
    private TextBounds cyrillicCapBounds;
    private TextBounds latinCapBounds;
    @Getter
    private final Font font;

    public FontRenderer(FontAtlas atlas, float size) {
        this(atlas, size, size);
    }

    public FontRenderer(FontAtlas atlas, float size, float exposedSize) {
        this(atlas, null, size, exposedSize);
    }

    public FontRenderer(FontAtlas atlas, FontAtlas fallbackAtlas, float size, float exposedSize) {
        this.atlas = atlas;
        this.fallbackAtlas = fallbackAtlas;
        this.size = size;
        this.disabled = false;
        this.font = new Font("SansSerif", Font.PLAIN, Math.max(1, Math.round(exposedSize)));
        this.atlas.forceLoad();
        if (fallbackAtlas != null) {
            fallbackAtlas.forceLoad();
        }
    }

    private FontRenderer(float exposedSize) {
        this.atlas = null;
        this.fallbackAtlas = null;
        this.size = 0.0F;
        this.disabled = true;
        this.font = new Font("SansSerif", Font.PLAIN, Math.max(1, Math.round(exposedSize)));
    }

    public static FontRenderer disabled(float exposedSize) {
        return new FontRenderer(exposedSize);
    }

    public static void nextHudWidget() {
        PIPELINE.nextWidget();
    }

    public static void flushQueuedText(net.minecraft.client.gui.DrawContext context) {
        PIPELINE.flushQueuedText(context);
    }

    public static void closePipeline() {
        PIPELINE.close();
    }

    public record TextOcclusion(float x, float y, float width, float height) {
    }

    public static void flushQueuedText(net.minecraft.client.gui.DrawContext context,
                                       java.util.List<TextOcclusion> occlusions) {
        PIPELINE.flushQueuedText(context, occlusions);
    }

    public static void setMenuTextBatchActive(boolean active) {
        FontPipeline.setMenuTextBatchActive(active);
    }

    public static boolean isMenuTextBatchActive() {
        return FontPipeline.isMenuTextBatchActive();
    }

    public void drawText(MatrixStack matrix, Text text, double x, double y) {
        StringBuilder builder = new StringBuilder();
        findStyle(builder, text);
        drawString(matrix, builder.toString(), x, y, ColorUtil.getText());
    }

    public void findStyle(StringBuilder builder, Text component) {
        component.visit((style, string) -> {
            if (style.getColor() != null) {
                builder.append(ColorUtil.formatting(0xFF000000 | style.getColor().getRgb()));
            }
            builder.append(string);
            if (style.getColor() != null) builder.append(Formatting.RESET);
            return java.util.Optional.empty();
        }, Style.EMPTY);
    }

    public void drawStringWithScroll(MatrixStack matrix, String text, double x, double y, float width, int color) {
        String separation = "  |  ";
        float textWidth = getStringWidth(text + separation);
        if (textWidth - width < 10) {
            drawString(matrix, text, x, y, color);
            return;
        }
        drawString(matrix, text + separation + text, x - MathUtil.textScrolling(textWidth), y, color);
    }

    public void drawString(MatrixStack matrix, String text, double x, double y, int color) {
        if (disabled) return;
        drawProcessed(processText(text), x, y, color);
    }

    /** Anchor the visible bounds at the left (0), centre (0.5) or right (1) edge. */
    public float drawAligned(String text, float anchor, float baseline, float alignment, int color) {
        if (disabled || text == null || text.isEmpty()) return 0.0F;
        String processed = processText(text);
        // Keep the cap-height reference glyphs independent of text replacement.
        TextBounds bounds = "H".equals(text) || "Н".equals(text)
                ? getStringBounds(text) : processedBounds(processed);
        float left = alignment == 0.0F ? anchor : anchor - bounds.width() * alignment;
        drawProcessed(processed, left - bounds.x(), baseline, color);
        return bounds.width();
    }

    private void drawProcessed(String text, double x, double y, int color) {
        if (text.isEmpty()) return;
        y += Render2DUtil.getTextYOffset();
        color = Render2DUtil.applyRenderAlpha(color);
        if (ColorUtil.alpha(color) <= 0) return;
        FontAtlas drawAtlas = selectAtlas(text);
        var context = Render2DUtil.getActiveContext();
        if (context != null) {
            PIPELINE.drawTextQueued(context, drawAtlas, text, (float) x, (float) y, size, color);
        } else {
            PIPELINE.drawText(drawAtlas, text, (float) x, (float) y, size, color);
        }
    }

    public void drawGradientString(MatrixStack matrix, String text, double x, double y, int colorStart, int colorEnd) {
        if (disabled) return;
        text = processText(text);
        if (text.isEmpty()) return;
        y += Render2DUtil.getTextYOffset();
        colorStart = Render2DUtil.applyRenderAlpha(colorStart);
        colorEnd = Render2DUtil.applyRenderAlpha(colorEnd);
        if (ColorUtil.alpha(colorStart) <= 0 && ColorUtil.alpha(colorEnd) <= 0) return;
        FontAtlas drawAtlas = selectAtlas(text);
        float cursorX = (float) x;
        int visibleLength = Math.max(1, stripFormatting(text).length() - 1);
        int index = 0;
        for (int offset = 0; offset < text.length(); ) {
            int codePoint = text.codePointAt(offset);
            int charCount = Character.charCount(codePoint);
            int consumed = getFormattingLength(text, offset, charCount);
            if (consumed > 0) {
                offset += consumed;
                continue;
            }

            String glyphText = getGlyphString(codePoint);
            int color = interpolateColor(colorStart, colorEnd, (float) index / visibleLength);
            if (Render2DUtil.getActiveContext() != null) {
                PIPELINE.drawTextQueued(Render2DUtil.getActiveContext(), drawAtlas, glyphText, cursorX, (float) y, size, color);
            } else {
                PIPELINE.drawText(drawAtlas, glyphText, cursorX, (float) y, size, color);
            }
            cursorX += PIPELINE.getTextWidth(drawAtlas, glyphText, size);
            index++;
            offset += charCount;
        }
    }

    public void drawCenteredString(MatrixStack stack, String text, double x, double y, int color) {
        drawString(stack, text, x - getStringWidth(text) / 2F, y, color);
    }

    public void drawGlowCenteredString(MatrixStack stack, String text, double x, double y, int color) {
        if (disabled) return;
        text = processText(text);
        var context = Render2DUtil.getActiveContext();
        color = Render2DUtil.applyRenderAlpha(color);
        if (context == null || text.isEmpty() || ColorUtil.alpha(color) <= 0) return;
        PIPELINE.drawTextGlowQueued(context, selectAtlas(text), text,
                (float) x - getStringWidth(text) / 2.0F,
                (float) y + Render2DUtil.getTextYOffset(), size, color);
    }

    // Evict a small fraction on overflow so a burst of changing labels does not
    // invalidate all measurements at once. Keep concurrent reads lock-free.
    private static void trimMeasurements(Map<String, ?> cache) {
        if (cache.size() <= 2048) return;
        var keys = cache.keySet().iterator();
        for (int i = 0; i < 128 && keys.hasNext(); i++) {
            keys.next();
            keys.remove();
        }
    }

    public float getStringWidth(Text text) {
        return text != null ? getStringWidth(text.getString()) : 0;
    }

    public float getStringWidth(String text) {
        if (disabled || text == null || text.isEmpty()) return 0.0F;
        String processed = processText(text);
        Float cached = widthCache.get(processed);
        if (cached != null) return cached;
        float width = PIPELINE.getTextWidth(selectAtlas(processed), processed, size);
        trimMeasurements(widthCache);
        widthCache.put(processed, width);
        return width;
    }

    public float getStringHeight(Text text) {
        return text != null ? getStringHeight(text.getString()) : 0;
    }

    public TextBounds getStringBounds(String text) {
        if (disabled || text == null || text.isEmpty()) return new TextBounds(0, 0, 0, 0);
        if ("Н".equals(text)) {
            if (cyrillicCapBounds == null) cyrillicCapBounds = PIPELINE.getTextBounds(selectAtlas("Н"), "Н", size);
            return cyrillicCapBounds;
        }
        if ("H".equals(text)) {
            if (latinCapBounds == null) latinCapBounds = PIPELINE.getTextBounds(selectAtlas("H"), "H", size);
            return latinCapBounds;
        }
        return processedBounds(processText(text));
    }

    private TextBounds processedBounds(String processed) {
        TextBounds cached = boundsCache.get(processed);
        if (cached != null) return cached;
        TextBounds bounds = PIPELINE.getTextBounds(selectAtlas(processed), processed, size);
        trimMeasurements(boundsCache);
        boundsCache.put(processed, bounds);
        return bounds;
    }

    public record TextBounds(float x, float y, float width, float height) {
    }

    public float getStringHeight(String text) {
        if (disabled) return 0.0F;
        String processed = processText(text == null || text.isEmpty() ? " " : text);
        Float cached = heightCache.get(processed);
        if (cached != null) return cached;
        float height = PIPELINE.getTextHeight(selectAtlas(processed), processed, size);
        trimMeasurements(heightCache);
        heightCache.put(processed, height);
        return height;
    }

    public boolean hasGlyph(int codePoint) {
        if (disabled) return false;
        return atlas.hasGlyph(codePoint) || fallbackAtlas != null && fallbackAtlas.hasGlyph(codePoint);
    }

    public void logMissingGlyphs(String text) {
        if (disabled) return;
        if (text == null || text.isEmpty()) return;
        for (int offset = 0; offset < text.length(); ) {
            int codePoint = text.codePointAt(offset);
            int charCount = Character.charCount(codePoint);
            int consumed = getFormattingLength(text, offset, charCount);
            if (consumed > 0) {
                offset += consumed;
                continue;
            }
            if (codePoint != '\n' && !hasGlyph(codePoint) && LOGGED_MISSING_GLYPHS.add(codePoint)) {
                System.out.printf("[Recoin/Font] Missing Inter Bold glyph: U+%04X (%s)%n",
                        codePoint, new String(Character.toChars(codePoint)));
            }
            offset += charCount;
        }
    }

    private FontAtlas selectAtlas(String text) {
        if (fallbackAtlas == null || text == null || text.isEmpty()) {
            return atlas;
        }
        FontAtlas cached = atlasCache.get(text);
        if (cached != null) return cached;
        FontAtlas selected = scanAtlas(text);
        trimMeasurements(atlasCache);
        atlasCache.put(text, selected);
        return selected;
    }

    private FontAtlas scanAtlas(String text) {
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            int charCount = Character.charCount(codePoint);
            int consumed = getFormattingLength(text, i, charCount);
            if (consumed > 0) {
                i += consumed;
                continue;
            }
            if (codePoint != '\n' && !atlas.hasGlyph(codePoint)) {
                return fallbackAtlas;
            }
            i += charCount;
        }
        return atlas;
    }

    public String trimToWidth(String text, int maxWidth, boolean backwards) {
        return backwards ? trimToWidthBackwards(text, maxWidth) : trimToWidth(text, maxWidth);
    }

    public String trimToWidth(String text, int maxWidth) {
        return text.substring(0, getTrimmedLength(text, maxWidth));
    }

    private int getTrimmedLength(String text, int maxWidth) {
        WidthLimitingVisitor visitor = new WidthLimitingVisitor(maxWidth);
        visitForwards(text, visitor);
        return visitor.getLength();
    }

    public String trimToWidthBackwards(String text, int maxWidth) {
        MutableFloat widthLeft = new MutableFloat(maxWidth);
        MutableInt trimmedLength = new MutableInt(text.length());

        for (int i = text.length(); i > 0; ) {
            int codePoint = text.codePointBefore(i);
            int charCount = Character.charCount(codePoint);
            i -= charCount;
            widthLeft.subtract(getStringWidth(getGlyphString(codePoint)));
            if (widthLeft.floatValue() < 0) {
                trimmedLength.setValue(i + charCount);
                break;
            }
        }

        return text.substring(trimmedLength.intValue());
    }

    private boolean visitForwards(String text, WidthLimitingVisitor visitor) {
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            int charCount = Character.charCount(codePoint);
            if (!visitor.accept(i, codePoint)) return false;
            i += charCount;
        }
        return true;
    }

    public static boolean isTextStable() {
        return MinecraftClient.getInstance().currentScreen instanceof MenuScreen || !EventManager.hasSubscribers(TextFactoryEvent.class);
    }

    private String processText(String text) {
        if (text == null) return "";
        trimMeasurements(TEXT_CACHE);
        if (isTextStable()) {
            String fixed = TEXT_CACHE.get(text);
            return fixed != null ? fixed : TEXT_CACHE.computeIfAbsent(text, FontRenderer::fixMojibake);
        }
        long now = System.nanoTime();
        trimMeasurements(PROTECTED_CACHE);
        if (now - protectedCacheReset > 1_000_000_000L) {
            PROTECTED_CACHE.clear();
            protectedCacheReset = now;
        }
        String cached = PROTECTED_CACHE.get(text);
        if (cached != null) return cached;
        TextFactoryEvent event = new TextFactoryEvent(text);
        EventManager.callEvent(event);
        String processed = TEXT_CACHE.computeIfAbsent(NameProtect.fontText(event.getText()), FontRenderer::fixMojibake);
        PROTECTED_CACHE.put(text, processed);
        return processed;
    }

    private static String fixMojibake(String text) {
        if (text == null || text.isEmpty() || !looksLikeMojibake(text)) {
            return text;
        }
        try {
            String decoded = new String(text.getBytes(WINDOWS_1251), StandardCharsets.UTF_8);
            return mojibakeMarkers(decoded) < mojibakeMarkers(text) && formattingCount(decoded) >= formattingCount(text) ? decoded : text;
        } catch (Exception ignored) {
            return text;
        }
    }

    private static boolean looksLikeMojibake(String text) {
        return text.indexOf('\u0420') >= 0 || text.indexOf('\u0421') >= 0 || text.indexOf('\u00C2') >= 0 || text.indexOf('\uFFFD') >= 0;
    }

    private static int mojibakeMarkers(String text) {
        int markers = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u0420' || c == '\u0421' || c == '\u00C2' || c == '\uFFFD') markers++;
        }
        return markers;
    }

    private static int formattingCount(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00A7' || c == '\u23CF') count++;
        }
        return count;
    }

    private int getFormattingLength(String text, int index, int charCount) {
        int codePoint = text.codePointAt(index);
        if (codePoint == '\u0412' && index + charCount < text.length() && text.codePointAt(index + charCount) == '\u00A7') {
            charCount += Character.charCount('\u00A7');
            codePoint = '\u00A7';
        }

        if ((codePoint == '\u00A7' || codePoint == '&' || codePoint == '\uFFFD') && index + charCount < text.length()) {
            int next = text.codePointAt(index + charCount);
            if (next == '#' && index + charCount + 7 <= text.length()) return charCount + 7;
            if ("0123456789abcdefklmnor".indexOf(Character.toLowerCase((char) next)) >= 0) {
                return charCount + Character.charCount(next);
            }
        }
        if (codePoint == '\u23CF') {
            int end = text.indexOf('\u23CF', index + charCount);
            if (end > index) return end - index + 1;
        }
        return 0;
    }

    private String stripFormatting(String text) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            int charCount = Character.charCount(codePoint);
            int consumed = getFormattingLength(text, i, charCount);
            if (consumed > 0) {
                i += consumed;
                continue;
            }
            builder.appendCodePoint(codePoint);
            i += charCount;
        }
        return builder.toString();
    }

    private int interpolateColor(int colorStart, int colorEnd, float t) {
        float startAlpha = (colorStart >> 24 & 255) / 255.0F;
        float startRed = (colorStart >> 16 & 255) / 255.0F;
        float startGreen = (colorStart >> 8 & 255) / 255.0F;
        float startBlue = (colorStart & 255) / 255.0F;
        float endAlpha = (colorEnd >> 24 & 255) / 255.0F;
        float endRed = (colorEnd >> 16 & 255) / 255.0F;
        float endGreen = (colorEnd >> 8 & 255) / 255.0F;
        float endBlue = (colorEnd & 255) / 255.0F;

        int alpha = (int) ((startAlpha + t * (endAlpha - startAlpha)) * 255.0F);
        int red = (int) ((startRed + t * (endRed - startRed)) * 255.0F);
        int green = (int) ((startGreen + t * (endGreen - startGreen)) * 255.0F);
        int blue = (int) ((startBlue + t * (endBlue - startBlue)) * 255.0F);
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    private class WidthLimitingVisitor {
        private float widthLeft;
        @Getter
        private int length;

        private WidthLimitingVisitor(float maxWidth) {
            this.widthLeft = maxWidth;
        }

        public boolean accept(int index, int codePoint) {
            widthLeft -= getStringWidth(new String(Character.toChars(codePoint)));
            if (widthLeft >= 0) {
                length = index + Character.charCount(codePoint);
                return true;
            }
            return false;
        }
    }
}
