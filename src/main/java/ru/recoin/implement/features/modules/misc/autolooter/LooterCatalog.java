package ru.recoin.implement.features.modules.misc.autolooter;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

final class LooterCatalog {
    private record Special(boolean on, Predicate<ItemStack> match) {
    }

    private static final List<Special> SPECIALS = new ArrayList<>();
    private static final Map<Item, Boolean> ITEMS = new HashMap<>();

    private LooterCatalog() {
    }

    static {
        for (Item item : new Item[]{Items.NETHERITE_PICKAXE, Items.DIAMOND_PICKAXE, Items.DIAMOND_SWORD, Items.DIAMOND_HELMET,
                Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.NETHERITE_SWORD, Items.NETHERITE_HELMET,
                Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}) {
            ITEMS.put(item, true);
        }
        arrow("arrow-light", 16777215, "светов");
        arrow("arrow-agony", 0, "мучительн");
        arrow("arrow-blood", 16711680, "кровав");
        arrow("arrow-rejuvenation", 65280, "терапи");
        arrow("arrow-frost", 65535, "обледенен");
        arrow("arrow-zeus", 16776960, "зевс");
        for (String word : new String[]{"проклят", "мучительн", "дракон", "неизбежн", "сингуляр", "ледян", "пламен", "коварн"}) {
            SPECIALS.add(new Special(true, stack -> stack.getItem() == Items.PAPER && hasWords(stack, "скин", word)));
        }
        potion(16738740, "хлопушк");
        potion(3329330, "радиац");
        for (Item item : new Item[]{Items.DIAMOND, Items.DIAMOND_BLOCK, Items.ENDER_PEARL, Items.EXPERIENCE_BOTTLE, Items.COPPER_INGOT,
                Items.ANVIL, Items.DRIED_KELP, Items.COOKIE, Items.FERMENTED_SPIDER_EYE, Items.FIRE_CHARGE, Items.BREEZE_ROD,
                Items.SHULKER_SPAWN_EGG, Items.SHULKER_SHELL, Items.CONDUIT, Items.LEATHER}) {
            ITEMS.put(item, true);
        }
        for (Item item : new Item[]{Items.DIAMOND_AXE, Items.NETHERITE_AXE, Items.DIAMOND_SHOVEL, Items.NETHERITE_SHOVEL, Items.DIAMOND_HOE,
                Items.DIAMOND_HORSE_ARMOR, Items.NAME_TAG, Items.ARROW, Items.SPECTRAL_ARROW, Items.TIPPED_ARROW, Items.BOW, Items.CROSSBOW,
                Items.IRON_INGOT, Items.GOLD_INGOT, Items.COAL, Items.REDSTONE, Items.LAPIS_LAZULI, Items.IRON_HELMET, Items.IRON_CHESTPLATE,
                Items.GOLDEN_HELMET, Items.LEATHER_BOOTS, Items.BREAD, Items.COOKED_BEEF, Items.OBSIDIAN, Items.BOOK}) {
            ITEMS.put(item, false);
        }
    }

    private static void arrow(String ftid, int color, String word) {
        SPECIALS.add(new Special(true, stack -> stack.getItem() == Items.TIPPED_ARROW
                && (ftid(stack, ftid) || potionColor(stack, color) || hasWords(stack, "стрел", word))));
    }

    private static void potion(int color, String word) {
        SPECIALS.add(new Special(true, stack -> stack.getItem() == Items.SPLASH_POTION
                && (potionColor(stack, color) || hasWords(stack, word))));
    }

    private static boolean ftid(ItemStack stack, String id) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (data == null) return false;
        NbtCompound values = data.copyNbt().getCompoundOrEmpty("PublicBukkitValues");
        return id.equals(values.getString("minecraft:ftid", ""));
    }

    private static boolean potionColor(ItemStack stack, int color) {
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        return contents != null && contents.customColor().isPresent() && (contents.customColor().get() & 0xFFFFFF) == color;
    }

    private static String normalized(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);
        StringBuilder builder = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char value = name.charAt(i);
            if (value == 167) {
                i++;
            } else if (Character.isLetterOrDigit(value)) {
                builder.append(value);
            }
        }
        return builder.toString();
    }

    private static boolean hasWords(ItemStack stack, String... words) {
        String name = normalized(stack);
        for (String word : words) {
            if (!name.contains(word)) return false;
        }
        return true;
    }

    static boolean isValuable(ItemStack stack) {
        for (Special special : SPECIALS) {
            if (special.match().test(stack)) return special.on();
        }
        Boolean listed = ITEMS.get(stack.getItem());
        return listed != null ? listed : fallback(stack);
    }

    private static boolean fallback(ItemStack stack) {
        Item item = stack.getItem();
        String name = stack.getName().getString();
        if (name.contains("★") || name.contains("⚡")) return true;
        if (protectionThreeArmor(stack)) return false;
        if (item == Items.POTION || item == Items.SPLASH_POTION || item == Items.LINGERING_POTION
                || item == Items.GOLDEN_CARROT || item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.GOLDEN_APPLE
                || item == Items.NETHER_STAR || item == Items.BEACON || item == Items.ELYTRA || item == Items.TOTEM_OF_UNDYING
                || item == Items.DRAGON_HEAD || item == Items.WITHER_SKELETON_SKULL || item == Items.VILLAGER_SPAWN_EGG
                || item == Items.ZOMBIE_VILLAGER_SPAWN_EGG) {
            return true;
        }
        if (item == Items.ENCHANTED_BOOK) return hasEnchantment(stack.get(DataComponentTypes.STORED_ENCHANTMENTS), Enchantments.MENDING, -1);
        String path = Registries.ITEM.getId(item).getPath();
        if (path.endsWith("_axe")) return false;
        return path.contains("diamond") || path.contains("netherite") || path.contains("emerald_ore");
    }

    private static boolean protectionThreeArmor(ItemStack stack) {
        return stack.contains(DataComponentTypes.EQUIPPABLE)
                && hasEnchantment(stack.get(DataComponentTypes.ENCHANTMENTS), Enchantments.PROTECTION, 3);
    }

    private static boolean hasEnchantment(ItemEnchantmentsComponent component, RegistryKey<Enchantment> key, int level) {
        if (component == null) return false;
        for (RegistryEntry<Enchantment> entry : component.getEnchantments()) {
            if (entry.matchesKey(key) && (level < 0 || component.getLevel(entry) == level)) return true;
        }
        return false;
    }
}
