package ru.recoin.common.util.item;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import ru.recoin.common.QuickImports;
import ru.recoin.common.QuickLogger;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Arrays;
import java.util.Objects;

public final class CooldownReadyNotifier implements QuickImports, QuickLogger {
    public static final CooldownReadyNotifier INSTANCE = new CooldownReadyNotifier();

    private final Map<Identifier, ItemStack> knownItems = new HashMap<>();
    private final Map<Identifier, ItemStack> activeCooldowns = new HashMap<>();
    private ClientWorld world;
    private ItemCooldownManager manager;
    private ItemStack[] inventorySnapshot = new ItemStack[0];
    private boolean[] recognizedItems = new boolean[0];
    private String language;

    private CooldownReadyNotifier() {
    }

    private boolean updateSession() {
        ItemCooldownManager current = mc.player == null ? null : mc.player.getItemCooldownManager();
        if (world != mc.world || manager != current || mc.player == null || !mc.player.isAlive()) {
            knownItems.clear();
            activeCooldowns.clear();
            world = mc.world;
            manager = current;
            Arrays.fill(inventorySnapshot, null);
        }
        return world != null && manager != null && mc.player != null && mc.player.isAlive();
    }

    public void remember(ItemStack stack) {
        if (updateSession()) rememberCurrent(stack);
    }

    private void rememberCurrent(ItemStack stack) {
        if (name(stack) != null) rememberKnown(stack);
    }

    private void rememberKnown(ItemStack stack) {
        Identifier group = manager.getGroup(stack);
        ItemStack known = knownItems.get(group);
        if (known != null && ItemStack.areItemsAndComponentsEqual(known, stack)) return;
        knownItems.put(group, stack.copyWithCount(1));
    }

    public void tick() {
        if (!updateSession()) return;
        int size = mc.player.getInventory().size();
        if (inventorySnapshot.length != size + 1) {
            inventorySnapshot = new ItemStack[size + 1];
            recognizedItems = new boolean[size + 1];
        }
        if (!Objects.equals(language, mc.options.language)) {
            language = mc.options.language;
            Arrays.fill(inventorySnapshot, null);
        }
        for (int slot = 0; slot <= size; slot++) {
            ItemStack stack = slot == size ? mc.player.getOffHandStack() : mc.player.getInventory().getStack(slot);
            if (inventorySnapshot[slot] == null || !ItemStack.areItemsAndComponentsEqual(inventorySnapshot[slot], stack)) {
                inventorySnapshot[slot] = stack.copyWithCount(1);
                recognizedItems[slot] = name(stack) != null;
            }
            if (recognizedItems[slot]) rememberKnown(stack);
        }

        var completed = activeCooldowns.entrySet().iterator();
        while (completed.hasNext()) {
            var tracked = completed.next();
            var cooldown = manager.entries.get(tracked.getKey());
            if (cooldown == null || cooldown.endTick <= manager.tick) {
                completed.remove();
                notifyReady(tracked.getValue());
            }
        }

        for (var entry : manager.entries.entrySet()) {
            if (entry.getValue().endTick <= manager.tick || activeCooldowns.containsKey(entry.getKey())) continue;
            ItemStack stack = knownItems.get(entry.getKey());
            if (stack == null && Registries.ITEM.containsId(entry.getKey())) {
                ItemStack fallback = Registries.ITEM.get(entry.getKey()).getDefaultStack();
                if (name(fallback) != null) stack = fallback;
            }
            if (stack != null) activeCooldowns.put(entry.getKey(), stack.copyWithCount(1));
        }
    }

    private void notifyReady(ItemStack stack) {
        Hud hud = Hud.getInstance();
        if (hud == null) return;
        Text message = UseTrackerText.cooldownReady(stack);
        if (hud.cooldownReadyChat.isValue()) mc.inGameHud.getChatHud().addMessage(message);
    }

    private static String name(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        if (stack.isOf(Items.ENDER_PEARL)) return "Перка";
        if (stack.isOf(Items.CHORUS_FRUIT)) return "Хорус";
        if (stack.isOf(Items.WIND_CHARGE)) return "Заряд ветра";
        if (stack.isOf(Items.FIRE_CHARGE)) return "Огненный шар";
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);
        if (stack.isOf(Items.ENDER_EYE) || name.contains("дезориент")) return "Дезка";
        if (stack.isOf(Items.NETHERITE_SCRAP) || stack.isOf(Items.POPPED_CHORUS_FRUIT)
                || name.contains("трап") || name.contains("ловушк")) return "Трапка";
        return null;
    }
}
