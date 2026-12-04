package ru.recoin.common.script.adapter;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import lombok.experimental.UtilityClass;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Arrays;
import java.util.List;

@UtilityClass
public class ScriptItems {
    private final String[] NO_STRINGS = new String[0];
    private final int[] NO_LEVELS = new int[0];
    private final Snapshot[] SNAPSHOTS = new Snapshot[256];
    private final ItemStack[] HANDLES = new ItemStack[4096];
    private int handleIndex;
    private int generation = 1;

    public hex.script.api.Item of(ItemStack stack) {
        hex.script.api.Item item = new hex.script.api.Item();
        if (stack == null || stack.isEmpty()) return item;
        Snapshot snapshot = snapshot(stack);
        item.set(snapshot.id, snapshot.name, stack.getCount(), stack.getDamage(), stack.getMaxDamage());
        item.handle(handle(stack));
        item.set(snapshot.maxCount, snapshot.armor, snapshot.toughness, snapshot.unbreakable, snapshot.stackable,
                snapshot.food, snapshot.tool, snapshot.armorPiece, snapshot.renamed);
        item.set(snapshot.enchants, snapshot.levels, snapshot.lore);
        return item;
    }

    public ItemStack stack(long handle) {
        if (handle == 0L || (int) (handle >>> 32) != generation) return ItemStack.EMPTY;
        ItemStack stack = HANDLES[(int) handle & 4095];
        return stack == null ? ItemStack.EMPTY : stack;
    }

    public ItemStack byId(String id) {
        Item item = item(id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    public Item item(String id) {
        if (id == null || id.isEmpty()) return null;
        Identifier identifier = Identifier.tryParse(id.indexOf(':') < 0 ? "minecraft:" + id : id);
        if (identifier == null || !Registries.ITEM.containsId(identifier)) return null;
        return Registries.ITEM.get(identifier);
    }

    public void tick() {
        if (handleIndex == 0) return;
        Arrays.fill(HANDLES, null);
        handleIndex = 0;
        if (++generation == 0) generation = 1;
    }

    private long handle(ItemStack stack) {
        int index = handleIndex++ & 4095;
        HANDLES[index] = stack;
        return (long) generation << 32 | index;
    }

    private Snapshot snapshot(ItemStack stack) {
        int slot = System.identityHashCode(stack) & 0xFF;
        Snapshot cached = SNAPSHOTS[slot];
        if (cached != null && cached.stack == stack) return cached;
        Snapshot created = create(stack);
        SNAPSHOTS[slot] = created;
        return created;
    }

    private Snapshot create(ItemStack stack) {
        Snapshot snapshot = new Snapshot();
        snapshot.stack = stack;
        snapshot.id = String.valueOf(Registries.ITEM.getId(stack.getItem()));
        snapshot.name = stack.getName().getString();
        snapshot.maxCount = stack.getMaxCount();
        snapshot.stackable = stack.isStackable();
        snapshot.unbreakable = stack.contains(DataComponentTypes.UNBREAKABLE);
        snapshot.food = stack.contains(DataComponentTypes.FOOD);
        snapshot.tool = stack.contains(DataComponentTypes.TOOL);
        snapshot.renamed = stack.contains(DataComponentTypes.CUSTOM_NAME);
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable != null) {
            EquipmentSlot slot = equippable.slot();
            AttributeModifiersComponent modifiers = stack.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
            snapshot.armorPiece = slot.isArmorSlot();
            snapshot.armor = (float) modifiers.applyOperations(EntityAttributes.ARMOR, 0.0, slot);
            snapshot.toughness = (float) modifiers.applyOperations(EntityAttributes.ARMOR_TOUGHNESS, 0.0, slot);
        }
        ItemEnchantmentsComponent enchantments = EnchantmentHelper.getEnchantments(stack);
        if (!enchantments.isEmpty()) {
            String[] ids = new String[enchantments.getSize()];
            int[] levels = new int[ids.length];
            int index = 0;
            for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : enchantments.getEnchantmentEntries()) {
                if (index >= ids.length) break;
                ids[index] = entry.getKey().getIdAsString();
                levels[index] = entry.getIntValue();
                index++;
            }
            snapshot.enchants = ids;
            snapshot.levels = levels;
        }
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore != null && !lore.lines().isEmpty()) {
            List<Text> lines = lore.lines();
            String[] result = new String[lines.size()];
            for (int i = 0; i < result.length; i++) result[i] = lines.get(i).getString();
            snapshot.lore = result;
        }
        return snapshot;
    }

    private static final class Snapshot {
        ItemStack stack;
        String id = "minecraft:air";
        String name = "";
        int maxCount;
        float armor;
        float toughness;
        boolean unbreakable;
        boolean stackable;
        boolean food;
        boolean tool;
        boolean armorPiece;
        boolean renamed;
        String[] enchants = NO_STRINGS;
        int[] levels = NO_LEVELS;
        String[] lore = NO_STRINGS;
    }
}
