package ru.recoin.common.script.adapter;

import hex.script.api.Slots;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ScriptSlots {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final EquipmentSlot[] PARTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int[] ARMOR_SCREEN = {5, 6, 7, 8};
    private final Map<Object, Slots> slots = new HashMap<>();
    private final Map<Integer, Held> held = new LinkedHashMap<>();
    private final List<Integer> pending = new ArrayList<>();
    private int ids;

    public Slots slots(Object owner) {
        return slots.computeIfAbsent(owner, key -> new Slots(key, this::select, this::slot, this::armor, this::equip, this::close));
    }

    public void forget(Object owner) {
        slots.remove(owner);
        for (Integer id : held.keySet().toArray(new Integer[0])) {
            Held entry = held.get(id);
            if (entry != null && entry.owner == owner) {
                restore(held.remove(id));
                pending.remove(id);
            }
        }
    }

    public void tick() {
        if (pending.isEmpty()) return;
        for (Integer id : pending) restore(held.remove(id));
        pending.clear();
    }

    private void restore(Held entry) {
        if (entry != null && mc.player != null) choose(entry.original);
    }

    private void choose(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
        if (mc.interactionManager != null) mc.interactionManager.syncSelectedSlot();
    }

    private void close(int id, int mode) {
        if (!held.containsKey(id) || !mc.isOnThread()) return;
        switch (mode) {
            case 0 -> restore(held.remove(id));
            case 2 -> held.remove(id);
            default -> pending.add(id);
        }
    }

    private int[] select(Object owner, int hotbar) {
        if (mc.player == null || hotbar < 0 || hotbar > 8 || !mc.isOnThread()) return null;
        int original = mc.player.getInventory().getSelectedSlot();
        choose(hotbar);
        int id = ++ids;
        held.put(id, new Held(owner, hotbar, original));
        return new int[]{id, hotbar, original};
    }

    private int slot(int query, int hotbar) {
        if (mc.player == null || (query != 0 && !mc.isOnThread())) return -1;
        return switch (query) {
            case 1 -> {
                if (hotbar < 0 || hotbar > 8) yield -1;
                choose(hotbar);
                yield hotbar;
            }
            case 2 -> {
                int selected = mc.player.getInventory().getSelectedSlot();
                mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selected));
                yield selected;
            }
            default -> mc.player.getInventory().getSelectedSlot();
        };
    }

    private int armor(int part, boolean equip) {
        if (mc.player == null || part < 0 || part >= PARTS.length || !inventoryOpen()) return -1;
        EquipmentSlot slot = PARTS[part];
        int best = best(slot);
        if (best < 0) return -1;
        if (!equip) return best;
        return swap(part, best) ? 0 : -1;
    }

    private boolean equip(int part, int index) {
        if (mc.player == null || part < 0 || part >= PARTS.length || index < 0 || index >= 36 || !inventoryOpen()) return false;
        ItemStack stack = mc.player.getInventory().getStack(index);
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (stack.isEmpty() || equippable == null || equippable.slot() != PARTS[part]) return false;
        return swap(part, index);
    }

    private boolean inventoryOpen() {
        return mc.player.currentScreenHandler == mc.player.playerScreenHandler && mc.isOnThread() && mc.interactionManager != null;
    }

    private boolean swap(int part, int index) {
        int screen = index < 9 ? 36 + index : index;
        int sync = mc.player.playerScreenHandler.syncId;
        boolean worn = !mc.player.getEquippedStack(PARTS[part]).isEmpty();
        mc.interactionManager.clickSlot(sync, screen, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(sync, ARMOR_SCREEN[part], 0, SlotActionType.PICKUP, mc.player);
        if (worn) mc.interactionManager.clickSlot(sync, screen, 0, SlotActionType.PICKUP, mc.player);
        return true;
    }

    private int best(EquipmentSlot slot) {
        float current = score(mc.player.getEquippedStack(slot), slot);
        int best = -1;
        float bestScore = current;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
            if (stack.isEmpty() || equippable == null || equippable.slot() != slot) continue;
            float score = score(stack, slot);
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    private float score(ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty()) return 0.0F;
        hex.script.api.Item item = ScriptItems.of(stack);
        float score = item.armor() * 10.0F + item.toughness() * 4.0F;
        score += level(stack, Enchantments.PROTECTION) * 3.0F;
        score += level(stack, Enchantments.UNBREAKING) * 0.2F;
        if (stack.isDamageable()) score += (1.0F - (float) stack.getDamage() / Math.max(1, stack.getMaxDamage())) * 0.5F;
        return score;
    }

    private int level(ItemStack stack, RegistryKey<Enchantment> key) {
        if (mc.world == null) return 0;
        Optional<RegistryEntry.Reference<Enchantment>> entry = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(key);
        return entry.map(reference -> EnchantmentHelper.getLevel(reference, stack)).orElse(0);
    }

    private record Held(Object owner, int slot, int original) {
    }
}
