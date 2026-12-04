package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.List;

public enum BrewRecipe {
    STRENGTH("Сила",
            new Item[]{Items.NETHER_WART, Items.BLAZE_POWDER, Items.GLOWSTONE_DUST},
            List.of(Potions.AWKWARD, Potions.STRENGTH, Potions.STRONG_STRENGTH)),
    SPEED("Скорость",
            new Item[]{Items.NETHER_WART, Items.SUGAR, Items.GLOWSTONE_DUST},
            List.of(Potions.AWKWARD, Potions.SWIFTNESS, Potions.STRONG_SWIFTNESS)),
    FIRE_RESISTANCE("Огнестойкость",
            new Item[]{Items.NETHER_WART, Items.MAGMA_CREAM, Items.REDSTONE},
            List.of(Potions.AWKWARD, Potions.FIRE_RESISTANCE, Potions.LONG_FIRE_RESISTANCE)),
    INVISIBILITY("Невидимость",
            new Item[]{Items.NETHER_WART, Items.GOLDEN_CARROT, Items.FERMENTED_SPIDER_EYE, Items.REDSTONE},
            List.of(Potions.AWKWARD, Potions.NIGHT_VISION, Potions.INVISIBILITY, Potions.LONG_INVISIBILITY)),
    HEALING("Исцеление",
            new Item[]{Items.NETHER_WART, Items.GLISTERING_MELON_SLICE, Items.GLOWSTONE_DUST},
            List.of(Potions.AWKWARD, Potions.HEALING, Potions.STRONG_HEALING)),
    REGENERATION("Регенерация",
            new Item[]{Items.NETHER_WART, Items.GHAST_TEAR},
            List.of(Potions.AWKWARD, Potions.REGENERATION));

    public final String title;
    private final Item[] ingredients;
    private final List<RegistryEntry<Potion>> stages;

    BrewRecipe(String title, Item[] ingredients, List<RegistryEntry<Potion>> stages) {
        if (ingredients.length != stages.size() || ingredients.length == 0 || ingredients.length > 4) {
            throw new IllegalArgumentException("Invalid recipe stage count for " + title);
        }
        this.title = title;
        this.ingredients = ingredients;
        this.stages = stages;
    }

    public Item ingredient(int index) {
        return index >= 0 && index < ingredients.length ? ingredients[index] : Items.AIR;
    }

    public RegistryEntry<Potion> stage(int index) {
        return stages.get(Math.max(0, Math.min(index, stages.size() - 1)));
    }

    public int size() {
        return ingredients.length;
    }

    public int lastStage() {
        return ingredients.length - 1;
    }

    public int indexOf(Item item) {
        for (int i = 0; i < ingredients.length; i++) {
            if (ingredients[i] == item) return i;
        }
        return -1;
    }

    public static String[] titles() {
        BrewRecipe[] values = values();
        String[] titles = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            titles[i] = values[i].title;
        }
        return titles;
    }

    public static BrewRecipe byTitle(String title) {
        for (BrewRecipe recipe : values()) {
            if (recipe.title.equalsIgnoreCase(title)) return recipe;
        }
        return STRENGTH;
    }
}
