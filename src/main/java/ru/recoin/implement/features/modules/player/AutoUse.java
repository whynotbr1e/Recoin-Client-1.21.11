package ru.recoin.implement.features.modules.player;

import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.implement.events.player.TickEvent;

public class AutoUse extends Module {
    private static final int USE_TIMEOUT_TICKS = 45;
    private final MultiSelectSetting modes = new MultiSelectSetting("Mode", "Choose what will be used")
            .value("Eat", "Invisibility");
    private Slot sourceSlot;
    private Item expectedItem;
    private int initialCount;
    private int initialHunger;
    private int previousHotbar = -1;
    private int activeTicks;
    private int retryDelay;
    private boolean inventorySwap;
    private boolean directHotbar;
    private boolean observedUsing;
    private int postUseTicks;
    private boolean restoring;
    private boolean blockedUntilNeedClears;

    public AutoUse() {
        super("AutoUse", "Auto Use", ModuleCategory.PLAYER);
        setup(modes);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.interactionManager == null) return;
        if (retryDelay > 0) retryDelay--;
        if (sourceSlot != null) {
            tickActiveUse();
            return;
        }
        if (blockedUntilNeedClears) {
            if (wantedSlot() == null) blockedUntilNeedClears = false;
            else return;
        }
        if (retryDelay > 0 || PlayerInventoryComponent.isInventoryActionBusy()) return;

        Slot slot = wantedSlot();
        if (slot == null || mc.player.getItemCooldownManager().isCoolingDown(slot.getStack())) return;
        begin(slot);
    }

    private void begin(Slot slot) {
        sourceSlot = slot;
        expectedItem = slot.getStack().getItem();
        initialCount = slot.getStack().getCount();
        initialHunger = mc.player.getHungerManager().getFoodLevel();
        previousHotbar = mc.player.getInventory().getSelectedSlot();
        activeTicks = 0;
        observedUsing = false;
        restoring = false;

        boolean hotbar = slot.inventory == mc.player.getInventory() && slot.getIndex() >= 0 && slot.getIndex() < 9;
        directHotbar = hotbar && slot.getIndex() != previousHotbar;
        inventorySwap = !hotbar;
        if (directHotbar) mc.player.getInventory().setSelectedSlot(slot.getIndex());
        else if (inventorySwap) ScreenWalkInventorySync.swapHand(slot, Hand.MAIN_HAND, true);
    }

    public static AutoUse getInstance() {
        return ru.recoin.common.util.other.Instance.get(AutoUse.class);
    }

    public boolean isActivelyUsing() {
        return isState() && sourceSlot != null && !restoring;
    }

    private void tickActiveUse() {
        if (restoring) {
            if (!PlayerInventoryComponent.isInventoryActionBusy()) clearState();
            return;
        }
        if (!mc.player.getMainHandStack().isOf(expectedItem)) {
            if (!PlayerInventoryComponent.isInventoryActionBusy() && ++activeTicks > 25) finish();
            return;
        }

        activeTicks++;
        if (mc.player.isUsingItem()) observedUsing = true;

        if (observedUsing) {
            mc.options.useKey.setPressed(true);
            if (!mc.player.isUsingItem()) {
                finish();
                return;
            }
            if (activeTicks >= USE_TIMEOUT_TICKS) {
                finish();
                return;
            }
            return;
        }

        mc.options.useKey.setPressed(true);
        ActionResult result = mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        if (result.isAccepted() && !mc.player.isUsingItem()
                && mc.player.getMainHandStack().getMaxUseTime(mc.player) > 0) {
            mc.player.setCurrentHand(Hand.MAIN_HAND);
        }
        if (mc.player.isUsingItem()) {
            observedUsing = true;
        } else if (activeTicks >= 20) {
            finish();
        }
    }

    private void finish() {
        boolean timedOut = activeTicks >= USE_TIMEOUT_TICKS;
        mc.options.useKey.setPressed(false);
        if (timedOut && mc.player.isUsingItem()) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
        if (inventorySwap && sourceSlot != null && !PlayerInventoryComponent.isInventoryActionBusy()) {
            ScreenWalkInventorySync.swapHand(sourceSlot, Hand.MAIN_HAND, true);
            restoring = true;
        } else {
            if (directHotbar && previousHotbar >= 0) mc.player.getInventory().setSelectedSlot(previousHotbar);
            clearState();
        }
        retryDelay = 12;
        if (timedOut) blockedUntilNeedClears = true;
    }

    private Slot wantedSlot() {
        if (modes.isSelected("Eat") && mc.player.getHungerManager().isNotFull()) {
            Slot food = PlayerInventoryUtil.getFoodMaxSaturationSlot();
            if (food != null) return food;
        }
        if (modes.isSelected("Invisibility") && !PlayerIntersectionUtil.isPotionActive(StatusEffects.INVISIBILITY)) {
            return PlayerInventoryUtil.getPotion(StatusEffects.INVISIBILITY);
        }
        return null;
    }

    private void clearState() {
        sourceSlot = null;
        expectedItem = null;
        initialCount = 0;
        initialHunger = 0;
        previousHotbar = -1;
        activeTicks = 0;
        postUseTicks = 0;
        inventorySwap = false;
        directHotbar = false;
        observedUsing = false;
        restoring = false;
    }

    @Override
    public void deactivate() {
        if (mc.options != null) mc.options.useKey.setPressed(false);
        if (mc.player != null && mc.player.isUsingItem() && mc.interactionManager != null) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
        if (directHotbar && mc.player != null && previousHotbar >= 0) {
            mc.player.getInventory().setSelectedSlot(previousHotbar);
        } else if (inventorySwap && sourceSlot != null && mc.player != null
                && !PlayerInventoryComponent.isInventoryActionBusy()) {
            ScreenWalkInventorySync.swapHand(sourceSlot, Hand.MAIN_HAND, true);
        }
        clearState();
        blockedUntilNeedClears = false;
    }
}
