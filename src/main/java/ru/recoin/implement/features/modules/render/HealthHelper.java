package ru.recoin.implement.features.modules.render;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.implement.events.container.DrawSlotsEvent;


public class HealthHelper extends Module {
    private final MultiSelectSetting targets = new MultiSelectSetting("Предметы", "Какие предметы подсвечивать")
            .value("Вредные зелья", "Полезные зелья", "Золотые яблоки", "Зачарованные золотые яблоки")
            .selected("Вредные зелья", "Полезные зелья", "Золотые яблоки", "Зачарованные золотые яблоки");
    private final ColorSetting usefulPotionColor = new ColorSetting("Цвет полезных зелий", "Цвет подсветки полезных зелий")
            .value(0x663CFF78);

    public HealthHelper() {
        super("HealthHelper", "Health Helper", ModuleCategory.RENDER);
        setup(targets, usefulPotionColor);
    }

    @EventHandler
    public void onDrawSlots(DrawSlotsEvent event) {
        HandledScreen<?> screen = event.getScreen();
        DrawContext context = event.getDrawContext();

        for (Slot slot : screen.getScreenHandler().slots) {
            ItemStack stack = slot.getStack();
            int color = highlightColor(stack);
            if (color == 0) continue;
            context.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, color);
        }
    }

    private int highlightColor(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.isOf(Items.ARROW) || stack.isOf(Items.SPECTRAL_ARROW)
                || stack.isOf(Items.TIPPED_ARROW)) return 0;
        if (stack.isOf(Items.ENCHANTED_GOLDEN_APPLE) && targets.isSelected("Зачарованные золотые яблоки")) {
            return 0x669B59FF;
        }
        if (stack.isOf(Items.GOLDEN_APPLE) && targets.isSelected("Золотые яблоки")) {
            return 0x66FFD43B;
        }

        PotionContentsComponent potion = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (potion == null) return 0;
        int harmful = 0;
        int beneficial = 0;
        for (StatusEffectInstance effect : potion.getEffects()) {
            StatusEffectCategory category = effect.getEffectType().value().getCategory();
            if (category == StatusEffectCategory.HARMFUL) harmful++;
            else if (category == StatusEffectCategory.BENEFICIAL) beneficial++;
        }
        if (harmful > beneficial && targets.isSelected("Вредные зелья")) return 0x66FF3D4D;
        if (beneficial > 0 && targets.isSelected("Полезные зелья")) return usefulPotionColor.getColor();
        return 0;
    }
}
