package ru.recoin.implement.features.modules.player.autobrew;

public class BrewCounts {
    public final int[] ingredients = new int[4];
    public int glass;
    public int emptyBottles;
    public int waterBottles;
    public int finished;
    public int blazePowder;
    public int blazeRods;
    public int sugarCane;

    public int ingredient(int index) {
        return ingredients[index];
    }
}
