package ru.recoin.implement.screens.menu;

import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.other.MenuSearchQuery;
import java.util.List;

public final class MenuSearch {
    private static volatile MenuSearchQuery prepared = new MenuSearchQuery("");

    private MenuSearch() {}

    public static List<String> variants(String query) {
        return prepare(query).variants();
    }

    private static MenuSearchQuery prepare(String query) {
        MenuSearchQuery current = prepared;
        if (current.query().equals(query)) return current;
        current = new MenuSearchQuery(query);
        prepared = current;
        return current;
    }

    public static boolean matches(String text, String query) {
        if (query.isBlank()) return true;
        return prepare(query).matches(text);
    }

    public static void draw(MatrixStack matrices, FontRenderer font, String text, float x, float y, int color, String query) {
        if (query.isBlank()) {
            font.drawString(matrices, text, x, y, color);
            return;
        }
        for (MenuSearchQuery.Span span : prepare(query).highlights(text)) {
            font.drawString(matrices, span.text(),
                    x + font.getStringWidth(span.prefix()), y, span.highlighted() ? MenuStyle.accent() : color);
        }
    }
}
