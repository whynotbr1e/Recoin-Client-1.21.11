package ru.recoin.common.util.other;

import ru.recoin.api.system.font.FontRenderer;

import java.util.HashMap;
import java.util.Map;

public final class TextFitCache {
    private static final int LIMIT = 512;
    private final Map<Key, String> entries = new HashMap<>();

    public String get(FontRenderer font, String text, float width) {
        return FontRenderer.isTextStable() ? entries.get(new Key(font, text, width)) : null;
    }

    public String put(FontRenderer font, String text, float width, String value) {
        if (FontRenderer.isTextStable()) {
            if (entries.size() >= LIMIT) entries.clear();
            entries.put(new Key(font, text, width), value);
        }
        return value;
    }

    private record Key(FontRenderer font, String text, float width) {
    }
}
