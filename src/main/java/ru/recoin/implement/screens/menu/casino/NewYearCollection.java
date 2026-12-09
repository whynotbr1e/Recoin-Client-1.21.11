package ru.recoin.implement.screens.menu.casino;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.recoin.implement.features.modules.render.cosmetics.CosmeticWeaponModels;
import ru.recoin.implement.features.modules.render.cosmetics.Cosmetics;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class NewYearCollection {
    public static final String SWORD = "Леденцовый меч";
    public static final String MACE = "Ёлочная булава";
    public static final String WINGS = "Снежные крылья";
    public static final String SANTA = Cosmetics.SANTA;
    public static final List<String> ITEMS = List.of(SWORD, MACE, WINGS, SANTA);
    private static final Set<String> SET = Set.copyOf(ITEMS);
    private static final Map<String, ItemStack> ICONS = new ConcurrentHashMap<>();

    private NewYearCollection() {
    }

    public static boolean isLocked(String value) {
        return value != null && SET.contains(value) && !CasinoWallet.isUnlocked(value);
    }

    public static int unlockedCount() {
        int count = 0;
        for (String item : ITEMS) if (CasinoWallet.isUnlocked(item)) count++;
        return count;
    }

    public static ItemStack icon(String item) {
        if (item == null) return new ItemStack(Items.PLAYER_HEAD);
        return ICONS.computeIfAbsent(item, key -> switch (key) {
            case SWORD -> CosmeticWeaponModels.preview(new ItemStack(Items.NETHERITE_SWORD), SWORD, false);
            case MACE -> CosmeticWeaponModels.preview(new ItemStack(Items.MACE), MACE, true);
            case WINGS -> new ItemStack(Items.ELYTRA);
            default -> new ItemStack(Items.PLAYER_HEAD);
        });
    }
}
