package ru.recoin.api.system.font;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

public class Fonts {
    private static final String FALLBACK_ATLAS = "inter-bold";
    private static final Map<FontKey, FontRenderer> FONT_CACHE = new HashMap<>();
    private static final Map<String, FontAtlas> ATLAS_CACHE = new HashMap<>();
    private static final int SIZE_LOOKUP_LIMIT = 64;
    private static final FontRenderer[][] SIZE_LOOKUP = new FontRenderer[Type.values().length][SIZE_LOOKUP_LIMIT];

    public static FontRenderer create(float size, String name) {
        if (isIconFont(name)) {
            return FontRenderer.disabled(size);
        }
        FontAtlas atlas = getAtlas(name);
        atlas.forceLoad();
        if (atlas.getGlyphCount() == 0) {
            atlas = getAtlas(FALLBACK_ATLAS);
        }
        if (name.equals(Type.INTER_SEMI.getType())) {
            return new FontRenderer(atlas, getAtlas(FALLBACK_ATLAS), size / 2.0F, size);
        }
        return new FontRenderer(atlas, size / 2.0F, size);
    }

    private static boolean isIconFont(String name) {
        return name.equals(Type.ICONS.getType())
                || name.equals(Type.GUI_ICONS.getType())
                || name.equals(Type.HUD_ICONS.getType())
                || name.equals(Type.CATEGORY_ICONS.getType())
                || name.equals(Type.ICONSTYPETHO.getType())
                || name.equals(Type.MAINMENU_ICONS.getType());
    }

    static FontAtlas getAtlas(String name) {
        return ATLAS_CACHE.computeIfAbsent(name, path -> new FontAtlas(
                Identifier.of("recoin", "fonts/" + path + ".json"),
                Identifier.of("recoin", "fonts/" + path + ".png")
        ));
    }

    public static void init() {
        for (Type type : Type.values()) {
            for (int size = 4; size <= 32; size++) {
                getSize(size, type);
            }
        }
    }

    public static FontRenderer getSize(int size) {
        return getSize(size, Type.INTER_SEMI);
    }

    public static FontRenderer getSize(int size, Type type) {
        if (size < 0 || size >= SIZE_LOOKUP_LIMIT) {
            return FONT_CACHE.computeIfAbsent(new FontKey(size, type), key -> create(size, type.getType()));
        }
        FontRenderer[] row = SIZE_LOOKUP[type.ordinal()];
        FontRenderer font = row[size];
        if (font == null) {
            font = FONT_CACHE.computeIfAbsent(new FontKey(size, type), key -> create(size, type.getType()));
            row[size] = font;
        }
        return font;
    }

    public static FontRenderer getMenuSize(int size) {
        return getMenuSize(size, Type.INTER_SEMI);
    }

    public static FontRenderer getMenuSize(int size, Type type) {
        return getSize(Math.max(1, size + 1), type);
    }

    @Getter
    @RequiredArgsConstructor
    public enum Type {
        DIMASIK("dimasik-medium"),
        DIMASIK_ICONS("dimasik-icons"),
        INTER_SEMI("inter-semi"),
        INTER_BOLD("inter-bold"),
        ICONS("icons"),
        GUI_ICONS("guiicons"),
        HUD_ICONS("hudicons"),
        CATEGORY_ICONS("categoryicons"),
        ICONSTYPETHO("iconstypetho"),
        MAINMENU_ICONS("mainmenuicons"),
        COMBINED_ICONS("combined-icons");

        private final String type;
    }

    private record FontKey(int size, Type type) {
    }
}
