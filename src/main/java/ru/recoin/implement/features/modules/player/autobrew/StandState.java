package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

public class StandState {
    public BlockPos pos;
    public final ItemStack[] bottles = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    public StandStatus status = StandStatus.EMPTY;
    public ItemStack ingredient = ItemStack.EMPTY;
    public ItemStack fuelStack = ItemStack.EMPTY;
    public int brewTime;
    public int fuel;
    public int filledSlots;
    public int emptySlots;
    public int waterCount;
    public int waterSlots;
    public int firstCount;
    public int firstSlots;
    public int secondCount;
    public int secondSlots;
    public int thirdCount;
    public int thirdSlots;
    public int finalCount;
    public int finalSlots;
    public int foreignCount;
    public int foreignSlots;

    public StandState copy() {
        StandState copy = new StandState();
        copy.pos = pos == null ? null : pos.toImmutable();
        copy.status = status;
        copy.ingredient = ingredient.copy();
        copy.fuelStack = fuelStack.copy();
        copy.brewTime = brewTime;
        copy.fuel = fuel;
        copy.filledSlots = filledSlots;
        copy.emptySlots = emptySlots;
        copy.waterCount = waterCount;
        copy.waterSlots = waterSlots;
        copy.firstCount = firstCount;
        copy.firstSlots = firstSlots;
        copy.secondCount = secondCount;
        copy.secondSlots = secondSlots;
        copy.thirdCount = thirdCount;
        copy.thirdSlots = thirdSlots;
        copy.finalCount = finalCount;
        copy.finalSlots = finalSlots;
        copy.foreignCount = foreignCount;
        copy.foreignSlots = foreignSlots;
        for (int i = 0; i < bottles.length; i++) {
            copy.bottles[i] = bottles[i].copy();
        }
        return copy;
    }
}
