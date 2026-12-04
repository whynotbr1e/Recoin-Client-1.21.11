package ru.recoin.common.script.adapter;

import hex.script.api.Container;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

public final class ScriptContainer {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private final Container container = new Container(this::number, this::text, this::slot, this::click);

    public Container container() {
        return container;
    }

    private ScreenHandler handler() {
        if (mc.player == null) return null;
        ScreenHandler handler = mc.player.currentScreenHandler;
        return handler != null && handler != mc.player.playerScreenHandler ? handler : null;
    }

    private int size(ScreenHandler handler) {
        int size = 0;
        for (Slot slot : handler.slots) {
            if (slot.inventory != mc.player.getInventory()) size++;
        }
        return size;
    }

    private int number(int query) {
        ScreenHandler handler = handler();
        if (handler == null) return 0;
        return switch (query) {
            case 1 -> handler.syncId;
            case 2 -> size(handler);
            default -> 1;
        };
    }

    private String text(int query) {
        ScreenHandler handler = handler();
        if (handler == null) return "";
        if (query == 1) {
            try {
                return String.valueOf(Registries.SCREEN_HANDLER.getId(handler.getType()));
            } catch (Throwable e) {
                return "";
            }
        }
        return mc.currentScreen instanceof HandledScreen<?> screen ? screen.getTitle().getString() : "";
    }

    private hex.script.api.Item slot(int index) {
        ScreenHandler handler = handler();
        return handler != null && index >= 0 && index < size(handler) ? ScriptItems.of(handler.getSlot(index).getStack()) : new hex.script.api.Item();
    }

    private boolean click(int mode, int slot, int extra) {
        ScreenHandler handler = handler();
        if (handler == null || !mc.isOnThread() || mc.interactionManager == null) return false;
        if (mode == 4) {
            mc.player.closeHandledScreen();
            return true;
        }
        int button = switch (mode) {
            case 1 -> 0;
            case 2 -> extra != 40 && (extra < 0 || extra > 8) ? -1 : extra;
            case 3 -> 1;
            default -> extra == 1 ? 1 : 0;
        };
        if (button < 0 || slot < 0 || slot >= handler.slots.size()) return false;
        SlotActionType type = switch (mode) {
            case 1 -> SlotActionType.QUICK_MOVE;
            case 2 -> SlotActionType.SWAP;
            case 3 -> SlotActionType.THROW;
            default -> SlotActionType.PICKUP;
        };
        mc.interactionManager.clickSlot(handler.syncId, slot, button, type, mc.player);
        return true;
    }
}
