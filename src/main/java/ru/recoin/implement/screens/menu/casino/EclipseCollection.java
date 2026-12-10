package ru.recoin.implement.screens.menu.casino;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.recoin.implement.features.modules.render.cosmetics.CosmeticWeaponModels;
import ru.recoin.implement.features.modules.render.cosmetics.Cosmetics;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class EclipseCollection {
    public static final String SWORD = "Клинок Затмения";
    public static final String MACE = "Молот Затмения";
    public static final String MODEL = Cosmetics.ECLIPSE;
    public static final String WINGS = "Крылья Затмения";
    public static final String WATCH = "Часы Затмения";
    public static final String PET = "Дух Затмения";
    public static final List<String> ITEMS = List.of(SWORD, MACE, MODEL, WINGS, WATCH, PET);
    public static final LocalDate LAST_DAY = LocalDate.of(2027, 1, 31);
    private static final Set<String> SET = Set.copyOf(ITEMS);
    private static final Map<String, ItemStack> ICONS = new ConcurrentHashMap<>();

    private EclipseCollection() {
    }

    public static boolean isAvailable() {
        return !LocalDate.now().isAfter(LAST_DAY);
    }

    public static boolean contains(String value) {
        return value != null && SET.contains(value);
    }

    public static boolean isLocked(String value) {
        return contains(value) && !CasinoWallet.isUnlocked(value);
    }

    public static int unlockedCount() {
        int count = 0;
        for (String item : ITEMS) if (CasinoWallet.isUnlocked(item)) count++;
        return count;
    }

    public static ItemStack icon(String item) {
        if (item == null) return new ItemStack(Items.WITHER_SKELETON_SKULL);
        return ICONS.computeIfAbsent(item, key -> switch (key) {
            case SWORD -> CosmeticWeaponModels.preview(new ItemStack(Items.NETHERITE_SWORD), SWORD, false);
            case MACE -> CosmeticWeaponModels.preview(new ItemStack(Items.MACE), MACE, true);
            case WINGS -> new ItemStack(Items.ELYTRA);
            case WATCH -> new ItemStack(Items.CLOCK);
            case PET -> new ItemStack(Items.ENDER_EYE);
            default -> new ItemStack(Items.WITHER_SKELETON_SKULL);
        });
    }
}
