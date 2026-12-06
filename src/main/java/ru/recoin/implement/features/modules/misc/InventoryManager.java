package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.core.Main;
import ru.recoin.implement.events.container.HandledScreenEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.screens.inventorymanager.InventoryManagerScreen;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class InventoryManager extends Module {
    public static final int INVENTORY_SIZE = 36;
    private static final int PRESET_COUNT = 3;

    private final AutoInventory catalogOwner;
    private final SelectSetting preset = new SelectSetting("Раскладка", "Активная раскладка")
            .value("Раскладка 1", "Раскладка 2", "Раскладка 3")
            .selected("Раскладка 1");
    private final TextSetting[] savedLayouts = {
            hiddenLayout("InventoryLayout1"), hiddenLayout("InventoryLayout2"),
            hiddenLayout("InventoryLayout3")
    };
    private final ButtonSetting editor = new ButtonSetting("Редактор раскладок", "Визуально настроить инвентарь")
            .setButtonName("Открыть").setRunnable(this::openEditor);
    private final ButtonSetting apply = new ButtonSetting("Разложить сет", "Моментально применить активную раскладку")
            .setButtonName("Разложить").setRunnable(this::applyActiveLayout);
    private transient List<LayoutSlot> applyingLayout = List.of();
    private final transient Set<Integer> fixedInventorySlots = new HashSet<>();
    private transient int applyCursor;
    private transient int appliedMoves;
    private transient boolean applying;
    private transient boolean temporaryTickRegistration;

    public InventoryManager(AutoInventory catalogOwner) {
        super("InventoryManager", "Inventory Manager", ModuleCategory.MISC);
        this.catalogOwner = catalogOwner;
        setup(preset, editor, apply, savedLayouts[0], savedLayouts[1], savedLayouts[2]);
    }

    private static TextSetting hiddenLayout(String name) {
        return new TextSetting(name, "Hidden saved inventory layout")
                .visible(() -> false).setText(emptyLayout());
    }

    private static String emptyLayout() {
        return java.util.stream.IntStream.range(0, INVENTORY_SIZE)
                .mapToObj(i -> "-").collect(Collectors.joining(","));
    }

    @Override
    public void activate() {
        openEditor();
    }

    @Override
    public void deactivate() {
        stopApplying();
    }

    public void openEditor() {
        openEditor(null);
    }

    public void openEditor(net.minecraft.client.gui.screen.Screen parent) {
        if (mc.player != null && mc.world != null) {
            mc.setScreen(new InventoryManagerScreen(this, parent));
        }
    }

    public AutoInventory catalogOwner() {
        return catalogOwner;
    }

    public int activePreset() {
        String value = preset.getSelected();
        if (value == null || value.isBlank()) return 0;
        char last = value.charAt(value.length() - 1);
        return Math.max(0, Math.min(PRESET_COUNT - 1, last - '1'));
    }

    public void selectPreset(int index) {
        int safe = Math.max(0, Math.min(PRESET_COUNT - 1, index));
        preset.setSelected("Раскладка " + (safe + 1));
    }

    public List<LayoutSlot> readLayout() {
        return readLayout(activePreset());
    }

    public List<LayoutSlot> readLayout(int presetIndex) {
        List<LayoutSlot> result = new ArrayList<>(INVENTORY_SIZE);
        String encoded = savedLayouts[Math.max(0, Math.min(PRESET_COUNT - 1, presetIndex))].getText();
        String[] tokens = encoded == null ? new String[0] : encoded.split(",", -1);
        for (int slot = 0; slot < INVENTORY_SIZE; slot++) {
            result.add(slot < tokens.length ? decode(tokens[slot]) : null);
        }
        return result;
    }

    public void saveLayout(List<LayoutSlot> layout) {
        List<String> encoded = new ArrayList<>(INVENTORY_SIZE);
        for (int slot = 0; slot < INVENTORY_SIZE; slot++) {
            LayoutSlot value = slot < layout.size() ? layout.get(slot) : null;
            encoded.add(value == null ? "-" : value.catalogIndex + ":" + Math.max(1, value.count));
        }
        savedLayouts[activePreset()].setText(String.join(",", encoded));
    }

    private LayoutSlot decode(String token) {
        if (token == null || token.isBlank() || token.equals("-")) return null;
        try {
            String[] parts = token.split(":", 2);
            int index = Integer.parseInt(parts[0]);
            int count = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
            if (index < 0 || index >= catalogOwner.catalog().size()) return null;
            return new LayoutSlot(index, Math.max(1, count));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public AutoInventory.Entry entry(LayoutSlot slot) {
        if (slot == null || slot.catalogIndex < 0 || slot.catalogIndex >= catalogOwner.catalog().size()) {
            return null;
        }
        return catalogOwner.catalog().get(slot.catalogIndex);
    }

    public void applyActiveLayout() {
        if (mc.player == null || mc.interactionManager == null) return;
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            message("Закройте сундук или другое хранилище");
            return;
        }
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
            message("Освободите предмет на курсоре");
            return;
        }

        applyingLayout = new ArrayList<>(readLayout());
        fixedInventorySlots.clear();
        applyCursor = 0;
        appliedMoves = 0;
        applying = true;
        if (!isState() && !temporaryTickRegistration) {
            Main.getInstance().getEventManager().register(this, TickEvent.class);
            temporaryTickRegistration = true;
        }
        applyNextSlot();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (applying) applyNextSlot();
    }

    private void applyNextSlot() {
        if (!applying) return;
        if (mc.player == null || mc.interactionManager == null
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            stopApplying();
            message("Раскладка остановлена: инвентарь недоступен");
            return;
        }
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;

        while (applyCursor < INVENTORY_SIZE) {
            int inventoryIndex = applyCursor++;
            AutoInventory.Entry wanted = entry(applyingLayout.get(inventoryIndex));
            if (wanted == null) continue;
            Slot target = playerSlot(inventoryIndex);
            if (target == null) continue;
            if (catalogOwner.matches(wanted, target.getStack())) {
                fixedInventorySlots.add(inventoryIndex);
                continue;
            }

            Slot source = findSource(wanted, inventoryIndex, fixedInventorySlots);
            if (source == null) continue;
            swap(source, target);
            if (catalogOwner.matches(wanted, target.getStack())) {
                fixedInventorySlots.add(inventoryIndex);
                appliedMoves++;
            }
            return;
        }
        stopApplying();
        message(appliedMoves == 0 ? "Раскладка уже применена или предметов не хватает"
                : "Раскладка применена, перемещено: " + appliedMoves);
    }

    private void stopApplying() {
        applying = false;
        applyingLayout = List.of();
        fixedInventorySlots.clear();
        if (temporaryTickRegistration) {
            Main.getInstance().getEventManager().unregister(this, TickEvent.class);
            temporaryTickRegistration = false;
        }
    }

    private Slot findSource(AutoInventory.Entry wanted, int targetIndex, Set<Integer> fixed) {
        for (Slot slot : mc.player.playerScreenHandler.slots) {
            if (slot.inventory != mc.player.getInventory() || slot.getIndex() < 0 || slot.getIndex() >= INVENTORY_SIZE
                    || slot.getIndex() == targetIndex
                    || fixed.contains(slot.getIndex())) continue;
            if (catalogOwner.matches(wanted, slot.getStack())) return slot;
        }
        return null;
    }

    private Slot playerSlot(int inventoryIndex) {
        for (Slot slot : mc.player.playerScreenHandler.slots) {
            if (slot.inventory == mc.player.getInventory() && slot.getIndex() == inventoryIndex) return slot;
        }
        return null;
    }

    private void swap(Slot source, Slot target) {
        int syncId = mc.player.playerScreenHandler.syncId;
        mc.interactionManager.clickSlot(syncId, source.id, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, target.id, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, source.id, 0, SlotActionType.PICKUP, mc.player);
    }

    public Map<AutoInventory.Entry, Missing> missingItems() {
        Map<AutoInventory.Entry, Integer> required = new LinkedHashMap<>();
        for (LayoutSlot slot : readLayout()) {
            AutoInventory.Entry entry = entry(slot);
            if (entry != null) required.merge(entry, slot.count, Integer::sum);
        }
        Map<AutoInventory.Entry, Missing> result = new LinkedHashMap<>();
        required.forEach((entry, count) -> {
            int have = catalogOwner.countInInventory(entry);
            if (have < count) result.put(entry, new Missing(have, count));
        });
        return result;
    }

    @EventHandler
    public void onInventoryRender(HandledScreenEvent event) {
        if (!(mc.currentScreen instanceof InventoryScreen screen)) return;
        Map<AutoInventory.Entry, Missing> missing = missingItems();
        DrawContext context = event.getDrawContext();
        int panelX = (screen.width + event.getBackgroundWidth()) / 2 + 7;
        int panelY = (screen.height - event.getBackgroundHeight()) / 2;
        int shown = Math.min(10, missing.size());
        int panelHeight = 31 + shown * 20 + (missing.size() > shown ? 14 : 0);
        context.fill(panelX, panelY, panelX + 166, panelY + panelHeight, 0xE80A0B12);
        context.fill(panelX, panelY, panelX + 166, panelY + 1, 0xFF7857FF);
        context.drawTextWithShadow(mc.textRenderer,
                missing.isEmpty() ? "Сет собран" : "Не хватает для сета",
                panelX + 8, panelY + 9, missing.isEmpty() ? 0xFF61D986 : 0xFFFF6875);
        int rowY = panelY + 27;
        int index = 0;
        for (Map.Entry<AutoInventory.Entry, Missing> row : missing.entrySet()) {
            if (index++ >= shown) break;
            ItemStack icon = catalogOwner.iconStack(row.getKey());
            context.drawItem(icon, panelX + 6, rowY - 3);
            String name = trim(row.getKey().name(), 17);
            context.drawTextWithShadow(mc.textRenderer, name, panelX + 27, rowY, 0xFFE9EBF5);
            Missing amount = row.getValue();
            context.drawTextWithShadow(mc.textRenderer, amount.have + "/" + amount.required,
                    panelX + 128, rowY, 0xFFFF6875);
            rowY += 20;
        }
        if (missing.size() > shown) {
            context.drawTextWithShadow(mc.textRenderer, "+ ещё " + (missing.size() - shown),
                    panelX + 8, rowY - 1, 0xFF9CA1B2);
        }
    }

    private String trim(String value, int max) {
        return value.length() <= max ? value : value.substring(0, Math.max(1, max - 1)) + "…";
    }

    private void message(String value) {
        if (mc.player != null) mc.player.sendMessage(ru.recoin.common.QuickLogger.clientMessage(Text.literal("§5[InventoryManager] §f" + value)), false);
    }

    public record LayoutSlot(int catalogIndex, int count) { }
    public record Missing(int have, int required) { }
}
