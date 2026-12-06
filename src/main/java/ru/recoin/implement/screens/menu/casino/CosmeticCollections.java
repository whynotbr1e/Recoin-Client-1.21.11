package ru.recoin.implement.screens.menu.casino;

import net.minecraft.item.ItemStack;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;

public final class CosmeticCollections {
    private CosmeticCollections() {
    }

    public static boolean isLocked(String value) {
        return NewYearCollection.isLocked(value) || EclipseCollection.isLocked(value);
    }

    public static ItemStack icon(String item) {
        return EclipseCollection.contains(item) ? EclipseCollection.icon(item) : NewYearCollection.icon(item);
    }

    public static String displayName(String item) {
        if (item == null || MenuDescriptionLocalizer.isRussian()) {
            return item;
        }
        return switch (item) {
            case EclipseCollection.SWORD -> "Eclipse Blade";
            case EclipseCollection.MACE -> "Eclipse Hammer";
            case EclipseCollection.WINGS -> "Eclipse Wings";
            case EclipseCollection.WATCH -> "Eclipse Watch";
            case EclipseCollection.PET -> "Eclipse Spirit";
            case NewYearCollection.SWORD -> "Candy Cane Sword";
            case NewYearCollection.MACE -> "Christmas Tree Mace";
            case NewYearCollection.WINGS -> "Snow Wings";
            default -> item;
        };
    }
}
