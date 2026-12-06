package ru.recoin.common.util.wardentest;

import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.util.Set;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.registry.Registries;
import net.minecraft.item.ItemStack;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.component.type.ItemEnchantmentsComponent;

public final class Class_086b2692 {
   public static Set<String> 字態 = Set.of(
      "diamond",
      "cooked_porkchop",
      "pufferfish",
      "book",
      "sculk",
      "glass_bottle",
      "honey_bottle",
      "shulker_shell",
      "bookshelf",
      "end_crystal",
      "anvil",
      "chipped_anvil",
      "damaged_anvil",
      "leather",
      "ender_chest",
      "ghast_tear",
      "name_tag",
      "sculk_sensor",
      "wither_rose",
      "cooked_mutton",
      "sculk_catalyst",
      "ink_sac",
      "trident",
      "enchanting_table",
      "echo_shard",
      "nautilus_shell"
   );
   public static Set<String> 字慌 = Set.of("villager_spawn_egg", "zombie_villager_spawn_egg");

   public static boolean 方岼(ItemStack var0) {
      if (!var0.contains(DataComponentTypes.CUSTOM_NAME)) {
         String var1 = Registries.ITEM.getId(var0.getItem()).getPath();
         return !var1.equals("enchanted_book") ? unwanted(var1) : !方岻(var0);
      } else {
         return false;
      }
   }

   public static boolean 方岻(ItemStack var0) {
      ItemEnchantmentsComponent var1 = (ItemEnchantmentsComponent)var0.get(DataComponentTypes.STORED_ENCHANTMENTS);
      if (var1 != null) {
         for (Entry var3 : var1.getEnchantmentEntries()) {
            if (((RegistryEntry)var3.getKey()).matchesKey(Enchantments.UNBREAKING) && var3.getIntValue() >= 4) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean unwanted(String var0) {
      if (字態.contains(var0) || var0.startsWith("diamond_") || var0.startsWith("music_disc_")) {
         return true;
      } else {
         return var0.endsWith("_spawn_egg")
            ? !字慌.contains(var0)
            : var0.endsWith("_banner") || var0.endsWith("_banner_pattern") || var0.endsWith("_armor_trim_smithing_template");
      }
   }
}
