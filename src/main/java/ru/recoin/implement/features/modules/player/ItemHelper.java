package ru.recoin.implement.features.modules.player;

import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;

import java.util.List;
import java.util.function.Supplier;

public class ItemHelper extends Module {
    public static ItemHelper getInstance() { return Instance.get(ItemHelper.class); }
    private final BindSetting chorus = bind("Плод хоруса");
    private final BindSetting goldenApple = bind("Золотое яблоко");
    private final BindSetting enchantedApple = bind("Зачарованное золотое яблоко");
    private final BindSetting healingPotion = bind("Зелье исцеления");
    private final BindSetting shield = bind("Щит");
    private final BindSetting crossbow = bind("Арбалет");
    private final List<HeldItem> items = List.of(
            new HeldItem(chorus, () -> PlayerInventoryUtil.getSlot(Items.CHORUS_FRUIT, s -> true)),
            new HeldItem(goldenApple, () -> PlayerInventoryUtil.getSlot(Items.GOLDEN_APPLE, s -> true)),
            new HeldItem(enchantedApple, () -> PlayerInventoryUtil.getSlot(Items.ENCHANTED_GOLDEN_APPLE, s -> true)),
            new HeldItem(healingPotion, () -> PlayerInventoryUtil.getPotion(StatusEffects.INSTANT_HEALTH)),
            new HeldItem(shield, () -> PlayerInventoryUtil.getSlot(Items.SHIELD, s -> true)),
            new HeldItem(crossbow, () -> PlayerInventoryUtil.getSlot(Items.CROSSBOW, s -> true))
    );

    private HeldItem active;
    private HeldItem waitForRelease;
    private Slot sourceSlot;
    private Item expectedItem;
    private int selectedHotbarSlot = -1;
    private int phaseTicks;
    private int useAttempts;
    private int initialStackCount;
    private boolean swapped;
    private boolean selectedDirectly;
    private boolean observedUsing;
    private int activeUseTicks;

    public ItemHelper() {
        super("ItemHelper", "Item Helper", ModuleCategory.PLAYER);
        setup(chorus, goldenApple, enchantedApple, healingPotion, shield, crossbow);
    }

    private static BindSetting bind(String name) {
        return new BindSetting(name, "Удерживайте клавишу для использования").setType(0);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.interactionManager == null) return;

        HeldItem held = findHeldBind();
        if (held == null) waitForRelease = null;

        if (active == null) {
            if (held != null && held != waitForRelease) begin(held);
            return;
        }

        if (!isPhysicallyHeld(active)) {
            restore(true);
            return;
        }

        if (!mc.player.getMainHandStack().isOf(expectedItem)) {
            if (PlayerInventoryComponent.isInventoryActionBusy()) return;
            if (observedUsing || ++phaseTicks > 20) restore(true);
            return;
        }

        if (mc.player.getMainHandStack().getCount() < initialStackCount) {
            restore(true);
            return;
        }

        if (++activeUseTicks >= 45) {
            restore(true);
            return;
        }

        mc.options.useKey.setPressed(true);

        if (!observedUsing) {
            if (mc.player.isUsingItem()) {
                observedUsing = true;
                phaseTicks = 0;
                return;
            }

            startUsing();

            if (mc.player.isUsingItem()) {
                observedUsing = true;
                phaseTicks = 0;
                return;
            }

            if (mc.player.getMainHandStack().getMaxUseTime(mc.player) <= 0
                    && useAttempts > 0 && phaseTicks <= 0) {
                restore(true);
            } else if (useAttempts > 0 && ++phaseTicks >= 20) {
                restore(true);
            }
            return;
        }

        if (mc.player.isUsingItem()) {
            phaseTicks = 0;
            return;
        }

        restore(true);
    }

    private HeldItem findHeldBind() {
        return items.stream().filter(this::isPhysicallyHeld).findFirst().orElse(null);
    }

    private boolean isPhysicallyHeld(HeldItem item) {
        int key = item.bind().getKey();
        return item.bind().isVisible()
                && PlayerIntersectionUtil.isKey(PlayerIntersectionUtil.getKeyType(key), key);
    }

    private void begin(HeldItem item) {
        Slot slot = item.slot().get();
        if (slot == null || slot.getStack().isEmpty()) return;

        active = item;
        sourceSlot = slot;
        expectedItem = slot.getStack().getItem();
        initialStackCount = slot.getStack().getCount();
        selectedHotbarSlot = mc.player.getInventory().getSelectedSlot();
        phaseTicks = 0;
        useAttempts = 0;
        observedUsing = false;
        activeUseTicks = 0;

        boolean alreadySelected = slot.inventory == mc.player.getInventory()
                && slot.getIndex() == selectedHotbarSlot;
        boolean hotbar = slot.inventory == mc.player.getInventory() && slot.getIndex() >= 0 && slot.getIndex() < 9;
        selectedDirectly = hotbar && !alreadySelected;
        swapped = !alreadySelected && !hotbar;
        if (selectedDirectly) {
            mc.player.getInventory().setSelectedSlot(slot.getIndex());
        } else if (swapped) {
            ScreenWalkInventorySync.swapHand(slot, Hand.MAIN_HAND, true);
        }
    }

    private void startUsing() {
        useAttempts++;
        mc.options.useKey.setPressed(true);
        ActionResult result = mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        int maxUseTime = mc.player.getMainHandStack().getMaxUseTime(mc.player);

        if (maxUseTime > 0 && result.isAccepted() && !mc.player.isUsingItem()) {
            mc.player.setCurrentHand(Hand.MAIN_HAND);
        }

        if (mc.player.isUsingItem()) {
            observedUsing = true;
            phaseTicks = 0;
        }
    }

    private void restore(boolean latchUntilRelease) {
        if (mc.options != null) mc.options.useKey.setPressed(false);
        if (mc.player != null && mc.player.isUsingItem()) {
            mc.interactionManager.stopUsingItem(mc.player);
        }

        if (swapped && sourceSlot != null && mc.player != null) {
            ScreenWalkInventorySync.swapHand(sourceSlot, Hand.MAIN_HAND, true);
        }
        if (selectedDirectly && mc.player != null && selectedHotbarSlot >= 0) {
            mc.player.getInventory().setSelectedSlot(selectedHotbarSlot);
        }

        if (latchUntilRelease) waitForRelease = active;
        active = null;
        sourceSlot = null;
        expectedItem = null;
        selectedHotbarSlot = -1;
        phaseTicks = 0;
        useAttempts = 0;
        initialStackCount = 0;
        swapped = false;
        selectedDirectly = false;
        observedUsing = false;
        activeUseTicks = 0;
    }

    @Override
    public void deactivate() {
        if (active != null) restore(false);
        waitForRelease = null;
    }

    private record HeldItem(BindSetting bind, Supplier<Slot> slot) {
    }

    public boolean isUsingHelperItem() {
        return isState() && active != null;
    }

    public boolean isActivelyUsing() {
        return isState() && active != null;
    }
}
