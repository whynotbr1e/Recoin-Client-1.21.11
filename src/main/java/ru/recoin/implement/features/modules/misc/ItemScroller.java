package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.implement.events.container.HandledScreenEvent;

import java.util.LinkedList;
import java.util.Queue;

public final class ItemScroller extends Module {
    private final Queue<SlotReference> slotQueue = new LinkedList<>();
    private final StopWatch delayTimer = new StopWatch();
    private final ValueSetting delay = new ValueSetting("Delay", "Item scroller delay")
            .setValue(0).range(0, 1000).step(5);
    private int lastDraggedSlot = -1;
    private boolean throwComboDown;

    public ItemScroller() {
        super("ItemScroller", "Item Scroller", ModuleCategory.MISC);
        setup(delay);
    }

    @EventHandler
    public void onHandledScreen(HandledScreenEvent event) {
        if (mc.player == null || mc.interactionManager == null
                || !(mc.currentScreen instanceof HandledScreen<?>)) return;

        boolean throwCombo = isThrowComboHeld();
        if (throwCombo && !throwComboDown) {
            throwMatching(event.getSlotHover());
        }
        throwComboDown = throwCombo;

        if (isActivationHeld()) {
            Slot slot = event.getSlotHover();
            if (slot != null && slot.id != lastDraggedSlot && canMoveSlot(slot)) {
                SlotReference reference = new SlotReference(slot, slot.id);
                if (!slotQueue.contains(reference)) {
                    slotQueue.add(reference);
                }
            }
            lastDraggedSlot = slot == null ? -1 : slot.id;
        } else {
            lastDraggedSlot = -1;
        }

        while (!slotQueue.isEmpty()) {
            SlotReference reference = slotQueue.peek();
            if (reference == null || !canMoveSlot(reference.slot())) {
                slotQueue.poll();
                continue;
            }
            if (delay.getValue() > 0 && !delayTimer.every(delay.getValue())) {
                return;
            }
            slotQueue.poll();
            moveSlot(reference.slot(), reference.slotId());
            delayTimer.reset();
        }
    }

    @Override
    public void deactivate() {
        slotQueue.clear();
        lastDraggedSlot = -1;
        throwComboDown = false;
        super.deactivate();
    }

    private boolean isActivationHeld() {
        long window = mc.getWindow().getHandle();
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                && GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }

    private boolean isThrowComboHeld() {
        long window = mc.getWindow().getHandle();
        boolean control = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
        boolean shift = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        return control && shift && GLFW.glfwGetKey(window, GLFW.GLFW_KEY_Q) == GLFW.GLFW_PRESS;
    }

    private void throwMatching(Slot hovered) {
        if (hovered == null || !hovered.hasStack()) return;
        ItemStack sample = hovered.getStack().copy();
        boolean playerInventory = hovered.inventory == mc.player.getInventory();
        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (!slot.hasStack() || (slot.inventory == mc.player.getInventory()) != playerInventory
                    || !ItemStack.areItemsAndComponentsEqual(sample, slot.getStack())) continue;
            mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId,
                    slot.id, 1, SlotActionType.THROW, mc.player);
        }
    }

    private boolean canMoveSlot(Slot slot) {
        if (slot == null || !slot.hasStack() || slot.getStack().isEmpty()) return false;
        int id = slot.id;
        if (id < 0 || id >= 9) {
            return id >= 9 && id < 36 ? hasSpaceInRange(0, 9) : hasSpaceInRange(0, 36);
        }
        return hasSpaceInRange(9, 36);
    }

    private boolean hasSpaceInRange(int from, int to) {
        if (mc.player == null) return false;
        for (int index = from; index < to; index++) {
            ItemStack stack = mc.player.getInventory().getStack(index);
            if (stack.isEmpty() || stack.isStackable() && stack.getCount() < stack.getMaxCount()) {
                return true;
            }
        }
        return false;
    }

    private void moveSlot(Slot slot, int fallbackSlotId) {
        if (mc.player == null || mc.interactionManager == null) return;
        int slotId = slot == null ? fallbackSlotId : slot.id;
        if (slot != null && (!slot.hasStack() || slot.getStack().isEmpty())) return;
        mc.interactionManager.clickSlot(
                mc.player.currentScreenHandler.syncId,
                slotId,
                0,
                SlotActionType.QUICK_MOVE,
                mc.player
        );
    }

    private record SlotReference(Slot slot, int slotId) {
    }
}
