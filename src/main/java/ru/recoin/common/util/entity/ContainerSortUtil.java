package ru.recoin.common.util.entity;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ShulkerBoxScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@UtilityClass
public class ContainerSortUtil {
    private final Comparator<ItemStack> ORDER = Comparator
            .comparingInt((ItemStack stack) -> Registries.ITEM.getRawId(stack.getItem()))
            .thenComparing(stack -> stack.getName().getString())
            .thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed());

    public boolean isSortable(HandledScreen<?> screen) {
        ScreenHandler handler = screen.getScreenHandler();
        return handler instanceof GenericContainerScreenHandler
                || handler instanceof ShulkerBoxScreenHandler
                || handler instanceof PlayerScreenHandler;
    }

    public List<Slot> sortSlots(HandledScreen<?> screen, boolean playerSide) {
        MinecraftClient client = MinecraftClient.getInstance();
        List<Slot> result = new ArrayList<>();
        if (client.player == null) return result;
        for (Slot slot : screen.getScreenHandler().slots) {
            boolean playerSlot = slot.inventory == client.player.getInventory();
            if (playerSide) {
                if (playerSlot && slot.getIndex() >= 9 && slot.getIndex() < 36) result.add(slot);
            } else if (!playerSlot) {
                result.add(slot);
            }
        }
        return result;
    }

    public boolean step(HandledScreen<?> screen, boolean playerSide) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.interactionManager == null) return false;
        ScreenHandler handler = screen.getScreenHandler();
        if (!handler.getCursorStack().isEmpty()) return false;

        List<Slot> slots = sortSlots(screen, playerSide);

        for (int i = 0; i < slots.size(); i++) {
            ItemStack a = slots.get(i).getStack();
            if (a.isEmpty() || !a.isStackable() || a.getCount() >= slots.get(i).getMaxItemCount(a)) continue;
            for (int j = i + 1; j < slots.size(); j++) {
                ItemStack b = slots.get(j).getStack();
                if (!b.isEmpty() && ItemStack.areItemsAndComponentsEqual(a, b)) {
                    move(screen, slots.get(j), slots.get(i));
                    return true;
                }
            }
        }

        List<ItemStack> sorted = new ArrayList<>();
        for (Slot slot : slots) {
            if (slot.hasStack()) sorted.add(slot.getStack());
        }
        sorted.sort(ORDER);

        for (int i = 0; i < sorted.size(); i++) {
            Slot target = slots.get(i);
            ItemStack desired = sorted.get(i);
            if (same(target.getStack(), desired)) continue;
            for (int j = i + 1; j < slots.size(); j++) {
                if (same(slots.get(j).getStack(), desired)) {
                    move(screen, slots.get(j), target);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean same(ItemStack a, ItemStack b) {
        return a.getCount() == b.getCount() && ItemStack.areItemsAndComponentsEqual(a, b);
    }

    private void move(HandledScreen<?> screen, Slot from, Slot to) {
        MinecraftClient client = MinecraftClient.getInstance();
        ScreenHandler handler = screen.getScreenHandler();
        click(client, handler, from);
        click(client, handler, to);
        if (!handler.getCursorStack().isEmpty()) click(client, handler, from);
    }

    private void click(MinecraftClient client, ScreenHandler handler, Slot slot) {
        client.interactionManager.clickSlot(handler.syncId, slot.id, 0, SlotActionType.PICKUP, client.player);
    }
}
