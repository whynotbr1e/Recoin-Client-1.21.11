package ru.recoin.common.util.warden.navigation;

public record WardenSupplyPlan(int food, int speed, int invisibility, boolean useSpeed, boolean useInvisibility) {
    public static final int FOOD_TARGET = 3;

    public boolean needsFood() { return food < FOOD_TARGET; }
    public boolean needsSpeed() { return useSpeed && speed < 1; }
    public boolean needsInvisibility() { return useInvisibility && invisibility < 1; }
    public boolean incomplete() { return needsFood() || needsSpeed() || needsInvisibility(); }
}
