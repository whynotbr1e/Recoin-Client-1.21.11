package ru.recoin.implement.features.modules.player;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.events.container.DrawSlotsEvent;

import java.util.HashMap;
import java.util.Map;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class InventoryLayout extends Module {
    static String SLOT_SEPARATOR = ";";
    static String FIELD_SEPARATOR = "|";
    static int WRONG_COLOR = 0x55FF4A4A;

    ButtonSetting save = new ButtonSetting("Сохранить раскладку", "Запомнить, что сейчас лежит в каждом слоте")
            .setButtonName("Сохранить").setRunnable(this::saveLayout);
    ButtonSetting clear = new ButtonSetting("Очистить раскладку", "Забыть сохранённую раскладку")
            .setButtonName("Очистить").setRunnable(this::clearLayout);
    ValueSetting opacity = new ValueSetting("Прозрачность", "Насколько видны подсказки в пустых слотах")
            .setValue(0.4F).range(0.15F, 0.8F).step(0.05F);
    BooleanSetting markWrong = new BooleanSetting("Подсвечивать чужие", "Красным подсвечивать слоты, где лежит не тот предмет")
            .setValue(true);
    BooleanSetting strictNames = new BooleanSetting("Учитывать названия", "Отличать предметы с разными названиями, например зелья")
            .setValue(true);
    TextSetting storage = new TextSetting("Layout", "Сохранённая раскладка").setText("").visible(() -> false);

    Map<Integer, Entry> layout = new HashMap<>();
    Map<Integer, ItemStack> ghosts = new HashMap<>();
    @NonFinal
    String parsedFrom = null;

    public InventoryLayout() {
        super("InventoryLayout", "Inventory Layout", ModuleCategory.PLAYER);
        setup(save, clear, opacity, markWrong, strictNames, storage);
    }

    @EventHandler
    public void onDrawSlots(DrawSlotsEvent event) {
        syncLayout();
        if (layout.isEmpty()) return;
        HandledScreen<?> screen = event.getScreen();
        DrawContext context = event.getDrawContext();
        float alpha = opacity.getValue();

        for (Slot slot : screen.getScreenHandler().slots) {
            if (!(slot.inventory instanceof PlayerInventory)) continue;
            Entry expected = layout.get(slot.getIndex());
            if (expected == null) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) {
                ItemStack ghost = ghosts.computeIfAbsent(slot.getIndex(), index -> expected.display());
                if (!ghost.isEmpty()) {
                    Render2DUtil.defaultDrawStack(context, ghost, slot.x - 1, slot.y - 1, false, false, 1.0F, alpha, 0);
                }
            } else if (markWrong.isValue() && !expected.matches(stack, strictNames.isValue())) {
                context.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, WRONG_COLOR);
            }
        }
    }

    private void saveLayout() {
        if (mc.player == null) return;
        PlayerInventory inventory = mc.player.getInventory();
        StringBuilder out = new StringBuilder();
        int saved = 0;
        for (int index = 0; index < inventory.size(); index++) {
            ItemStack stack = inventory.getStack(index);
            if (stack.isEmpty()) continue;
            if (!out.isEmpty()) out.append(SLOT_SEPARATOR);
            out.append(index).append(FIELD_SEPARATOR)
                    .append(Registries.ITEM.getId(stack.getItem()))
                    .append(FIELD_SEPARATOR)
                    .append(escape(customName(stack)));
            saved++;
        }
        storage.setText(out.toString());
        syncLayout();
        for (int index = 0; index < inventory.size(); index++) {
            ItemStack stack = inventory.getStack(index);
            if (!stack.isEmpty()) ghosts.put(index, stack.copyWithCount(1));
        }
        mc.player.sendMessage(Text.literal("Раскладка сохранена: " + saved + " слотов"), true);
    }

    private void clearLayout() {
        storage.setText("");
        syncLayout();
        if (mc.player != null) mc.player.sendMessage(Text.literal("Раскладка очищена"), true);
    }

    private void syncLayout() {
        String text = storage.getText() == null ? "" : storage.getText();
        if (text.equals(parsedFrom)) return;
        parsedFrom = text;
        layout.clear();
        ghosts.clear();
        if (text.isBlank()) return;
        for (String part : text.split(SLOT_SEPARATOR)) {
            String[] fields = part.split("\\" + FIELD_SEPARATOR, 3);
            if (fields.length < 2) continue;
            try {
                int index = Integer.parseInt(fields[0]);
                Identifier id = Identifier.tryParse(fields[1]);
                if (id == null || !Registries.ITEM.containsId(id)) continue;
                layout.put(index, new Entry(Registries.ITEM.get(id), fields.length > 2 ? unescape(fields[2]) : ""));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private static String customName(ItemStack stack) {
        Text name = stack.get(DataComponentTypes.CUSTOM_NAME);
        return name == null ? "" : name.getString();
    }

    private static String escape(String text) {
        return text.replace("%", "%25").replace(SLOT_SEPARATOR, "%3B").replace(FIELD_SEPARATOR, "%7C");
    }

    private static String unescape(String text) {
        return text.replace("%7C", FIELD_SEPARATOR).replace("%3B", SLOT_SEPARATOR).replace("%25", "%");
    }

    private record Entry(Item item, String name) {
        boolean matches(ItemStack stack, boolean strict) {
            if (!stack.isOf(item)) return false;
            return !strict || name.isEmpty() || name.equals(customName(stack));
        }

        ItemStack display() {
            ItemStack stack = new ItemStack(item);
            if (!name.isEmpty()) stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
            return stack;
        }
    }
}
