package ru.recoin.implement.features.modules.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.implement.events.player.TickEvent;

import java.util.Locale;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ContainerStealer extends Module {
    StopWatch stopWatch = new StopWatch();

    SelectSetting modeSetting = new SelectSetting("Stealer Type", "Selects the type of stealer")
            .value("FunTime", "Default");
    ValueSetting delaySetting = new ValueSetting("Delay", "Delay between click on slot")
            .setValue(100).range(0, 1000).visible(() -> modeSetting.isSelected("Default"));

    public ContainerStealer() {
        super("ContainerStealer", "Container Stealer", ModuleCategory.MISC);
        setup(modeSetting, delaySetting);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null) return;
        switch (modeSetting.getSelected()) {
            case "FunTime" -> {
                if (mc.currentScreen instanceof GenericContainerScreen sh) {
                    String title = sh.getTitle().getString().toLowerCase(Locale.ROOT);
                    if (title.contains("мистическ") || title.contains("сокровище")) {
                        if (stopWatch.every(150)) {
                            Slot target = sh.getScreenHandler().slots.stream()
                                    .filter(s -> s.hasStack() && !s.inventory.equals(mc.player.getInventory()) && isFunTimeLoot(s.getStack()))
                                    .findFirst()
                                    .orElse(null);
                            if (target != null) {
                                PlayerInventoryUtil.clickSlot(target, 0, SlotActionType.QUICK_MOVE, true);
                            }
                        }
                    }
                }
            }
            case "Default" -> {
                if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler sh) {
                    if (stopWatch.every(delaySetting.getValue())) {
                        Slot target = sh.slots.stream()
                                .filter(s -> s.hasStack() && !s.inventory.equals(mc.player.getInventory()))
                                .findFirst()
                                .orElse(null);
                        if (target != null) {
                            PlayerInventoryUtil.clickSlot(target, 0, SlotActionType.QUICK_MOVE, true);
                        }
                    }
                }
            }
        }
    }

    private boolean isFunTimeLoot(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item == Items.GUNPOWDER
                || item == Items.PHANTOM_MEMBRANE
                || item == Items.NAUTILUS_SHELL
                || item == Items.GRAY_DYE;
    }

}

