package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.List;

public class BrewShortage {
    public final int[] ingredients = new int[4];
    public int bottles;
    public int glass;
    public int powderNeeded;
    public int powder;
    public int sugarFromCane;

    public int ingredient(int index) {
        return ingredients[index];
    }

    public boolean any() {
        if (glass > 0 || powder > 0) return true;
        for (int value : ingredients) {
            if (value > 0) return true;
        }
        return false;
    }

    public String describe(BrewRecipe recipe) {
        List<String> parts = new ArrayList<>();
        if (glass > 0) parts.add(BrewLogic.displayName(Items.GLASS) + " " + glass);
        if (powder > 0) parts.add(BrewLogic.displayName(Items.BLAZE_POWDER) + " " + powder);
        for (int i = 0; i < recipe.size(); i++) {
            if (ingredient(i) > 0) parts.add(BrewLogic.displayName(recipe.ingredient(i)) + " " + ingredient(i));
        }
        return "Не хватает: " + String.join(", ", parts);
    }
}
