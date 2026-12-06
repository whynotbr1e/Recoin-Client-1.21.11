package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import ru.recoin.common.QuickImports;

final class BrewLot implements QuickImports {
    private int target = -1;
    private ItemStack sample = ItemStack.EMPTY;

    boolean active() {
        return target >= 0;
    }

    void reset() {
        target = -1;
        sample = ItemStack.EMPTY;
    }

    static int ready(PlayerInventory inventory, int limit) {
        for (int i = 0; i < limit; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.getCount() == BrewMarket.SALE_COUNT && BrewProducts.combined(stack)) return i;
        }
        return -1;
    }

    boolean begin(PlayerInventory inventory) {
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.getMaxCount() < BrewMarket.SALE_COUNT || !BrewProducts.combined(stack)) continue;
            int total = 0;
            int partial = -1;
            int empty = -1;
            for (int j = 0; j < 36; j++) {
                ItemStack current = inventory.getStack(j);
                if (current.isEmpty()) {
                    if (empty < 0) empty = j;
                } else if (ItemStack.areItemsAndComponentsEqual(stack, current)) {
                    total += current.getCount();
                    if (current.getCount() < BrewMarket.SALE_COUNT && (partial < 0
                            || current.getCount() > inventory.getStack(partial).getCount())) partial = j;
                }
            }
            if (total >= BrewMarket.SALE_COUNT && (partial >= 0 || empty >= 0)) {
                sample = stack.copy();
                target = partial >= 0 ? partial : empty;
                return true;
            }
        }
        return false;
    }

    boolean tick(BrewClicks clicks, BrewTimer timer, boolean mayClick) {
        if (!active()) return false;
        if (mc.currentScreen != null || mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            reset();
            return false;
        }
        if (!mayClick) return true;

        var handler = mc.player.playerScreenHandler;
        var inventory = mc.player.getInventory();
        ItemStack cursor = handler.getCursorStack();
        ItemStack destination = inventory.getStack(target);
        if (!destination.isEmpty() && !same(destination) || destination.getCount() >= BrewMarket.SALE_COUNT) {
            if (!cursor.isEmpty()) {
                clicks.returnCursor();
                timer.reset();
            }
            reset();
            return true;
        }
        if (!cursor.isEmpty()) {
            if (same(cursor)) click(target, 1);
            else clicks.returnCursor();
            timer.reset();
            return true;
        }
        for (int i = 0; i < 36; i++) {
            if (i == target || !same(inventory.getStack(i))) continue;
            click(i, 0);
            timer.reset();
            return true;
        }
        reset();
        return false;
    }

    private boolean same(ItemStack stack) {
        return !stack.isEmpty() && ItemStack.areItemsAndComponentsEqual(stack, sample);
    }

    private static void click(int inventorySlot, int button) {
        int screenSlot = inventorySlot < 9 ? inventorySlot + 36 : inventorySlot;
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, screenSlot, button, SlotActionType.PICKUP, mc.player);
    }
}
