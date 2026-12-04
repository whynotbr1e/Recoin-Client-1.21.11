package ru.recoin.implement.screens.menu.casino;

import net.minecraft.item.ItemStack;

public final class CosmeticCollections {
    private CosmeticCollections() {
    }

    public static boolean isLocked(String value) {
        return NewYearCollection.isLocked(value) || EclipseCollection.isLocked(value);
    }

    public static ItemStack icon(String item) {
        return EclipseCollection.contains(item) ? EclipseCollection.icon(item) : NewYearCollection.icon(item);
    }
}
