package ru.recoin.implement.features.modules.misc;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.item.ClickSlotEvent;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

public final class LockSlot extends Module {
    public static LockSlot getInstance() {
        return Instance.get(LockSlot.class);
    }

    private final MultiSelectSetting slots = new MultiSelectSetting("Slots", "Locked hotbar slots")
            .value("1", "2", "3", "4", "5", "6", "7", "8", "9");
    private final BooleanSetting onlyPvp = new BooleanSetting("Only PvP", "Lock selected slots only during PvP");

    public LockSlot() {
        super("LockSlot", "Lock Slot", ModuleCategory.MISC);
        setup(slots, onlyPvp);
    }

    @EventHandler
    public void onClickSlot(ClickSlotEvent event) {
        if (event.getActionType() == SlotActionType.THROW && isLockedSlotId(event.getSlotId())) {
            event.cancel();
        }
    }

    public boolean shouldCancelSelectedSlotDrop(int selectedSlot) {
        return isActiveNow() && selectedSlot >= 0 && selectedSlot <= 8
                && slots.isSelected(String.valueOf(selectedSlot + 1));
    }

    private boolean isLockedSlotId(int slotId) {
        if (!isActiveNow() || mc.player == null || slotId < 0
                || slotId >= mc.player.currentScreenHandler.slots.size()) return false;
        Slot slot = mc.player.currentScreenHandler.getSlot(slotId);
        return slot.inventory == mc.player.getInventory()
                && slot.getIndex() >= 0 && slot.getIndex() <= 8
                && slots.isSelected(String.valueOf(slot.getIndex() + 1));
    }

    private boolean isActiveNow() {
        return isState() && (!onlyPvp.isValue() || ServerUtil.isPvp());
    }
}
