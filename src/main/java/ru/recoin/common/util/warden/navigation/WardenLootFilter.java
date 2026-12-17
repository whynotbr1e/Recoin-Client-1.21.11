package ru.recoin.common.util.warden.navigation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;

public final class WardenLootFilter {
   private static WardenLootFilter instance;
   private static final String[] DEFAULT_SKIPPED = new String[]{
      "piglin_head",
      "zombie_head",
      "disc_fragment_5",
      "ender_chest",
      "rib_armor_trim_smithing_template",
      "pufferfish",
      "echo_shard",
      "sculk",
      "creeper_head",
      "skull_banner_pattern",
      "nautilus_shell",
      "bolt_armor_trim_smithing_template",
      "cooked_mutton",
      "sculk_sensor",
      "ghast_tear",
      "blaze_spawn_egg",
      "enchanting_table"
   };
   private final Set<String> items = new LinkedHashSet<>();
   private final List<WardenLootFilter.NamedRule> named = new ArrayList<>();
   private final Set<String> books = new LinkedHashSet<>();
   private final Set<String> custom = new LinkedHashSet<>();
   private boolean onlyListed;

   public static WardenLootFilter getInstance() {
      if (instance == null) {
         instance = new WardenLootFilter();
         instance.load();
      }

      return instance;
   }

   public boolean isOnlyListed() {
      return this.onlyListed;
   }

   public void setOnlyListed(boolean enabledAE) {
      this.onlyListed = enabledAE;
      this.save();
   }

   public Set<String> getItems() {
      return this.items;
   }

   public List<WardenLootFilter.NamedRule> getNamed() {
      return this.named;
   }

   public Set<String> getBooks() {
      return this.books;
   }

   public Set<String> getCustom() {
      return this.custom;
   }

   public boolean containsCustom(String textCG) {
      return this.custom.contains(textCG);
   }

   public void toggleCustom(String textCH) {
      if (!this.custom.remove(textCH)) {
         this.custom.add(textCH);
      }

      this.save();
   }

   public int size() {
      return this.items.size() + this.named.size() + this.books.size() + this.custom.size();
   }

   public boolean contains(Item itemA) {
      return this.items.contains(Registries.ITEM.getId(itemA).getPath());
   }

   public boolean containsBook(String textCI) {
      return this.books.contains(textCI);
   }

   public void toggle(Item itemB) {
      String textCJ = Registries.ITEM.getId(itemB).getPath();
      if (!this.items.remove(textCJ)) {
         this.items.add(textCJ);
      }

      this.save();
   }

   public void toggleBook(String textCK) {
      if (!this.books.remove(textCK)) {
         this.books.add(textCK);
      }

      this.save();
   }

   public void removeNamed(WardenLootFilter.NamedRule namedRule) {
      this.named.remove(namedRule);
      this.save();
   }

   public String addFromHand(ItemStack itemStackD) {
      if (itemStackD != null && !itemStackD.isEmpty()) {
         if (itemStackD.isOf(Items.ENCHANTED_BOOK)) {
            ItemEnchantmentsComponent itemEnchantmentsComponent = (ItemEnchantmentsComponent)itemStackD.get(DataComponentTypes.STORED_ENCHANTMENTS);
            if (itemEnchantmentsComponent != null && !itemEnchantmentsComponent.isEmpty()) {
               int countGM = 0;

               for (RegistryEntry<?> registryEntry : itemEnchantmentsComponent.getEnchantments()) {
                  String textCL = registryEntry.getKey().map(registryKey -> registryKey.getValue().getPath()).orElse(null);
                  if (textCL != null && this.books.add(textCL)) {
                     countGM++;
                  }
               }

               this.save();
               return countGM > 0 ? "Книга добавлена: " + countGM + " чар." : "Эти чары уже в списке";
            }
         }

         String textCM = Registries.ITEM.getId(itemStackD.getItem()).getPath();
         String textCN = itemStackD.getName().getString();
         int countGN = !itemStackD.contains(DataComponentTypes.CUSTOM_NAME) && textCN.equals(itemStackD.getItem().getName().getString()) ? 0 : 1;
         if (countGN != 0) {
            WardenLootFilter.NamedRule namedRuleA = new WardenLootFilter.NamedRule(textCM, textCN);
            if (this.named.contains(namedRuleA)) {
               return "Уже в списке: " + textCN;
            }

            this.named.add(namedRuleA);
            this.save();
            return "Добавлено: " + textCN;
         } else if (this.items.add(textCM)) {
            this.save();
            return "Добавлено: " + textCN;
         } else {
            return "Уже в списке: " + textCN;
         }
      } else {
         return "В руке ничего нет";
      }
   }

   public void clear() {
      this.custom.clear();
      this.items.clear();
      this.named.clear();
      this.books.clear();
      this.save();
   }

   public void resetToDefaults() {
      this.custom.clear();
      this.items.clear();
      this.named.clear();
      this.books.clear();
      this.items.addAll(Arrays.asList(DEFAULT_SKIPPED));

      for (Item itemC : Registries.ITEM) {
         if (itemC.getDefaultStack().contains(DataComponentTypes.JUKEBOX_PLAYABLE)) {
            this.items.add(Registries.ITEM.getId(itemC).getPath());
         }
      }

      this.onlyListed = false;
      this.save();
   }

   public static boolean looseMatch(net.minecraft.item.ItemStack stack, String name) {
      return name.equals("Скины") ? stack.isOf(net.minecraft.item.Items.PAPER)
         : stack.getName().getString().toLowerCase(java.util.Locale.ROOT).contains(name.toLowerCase(java.util.Locale.ROOT));
   }

   public static ItemStack customIcon(String name) {
      return new ItemStack(net.minecraft.item.Items.PAPER);
   }

   public boolean isListed(ItemStack itemStackF) {
      if (this.contains(itemStackF.getItem())) {
         return true;
      }

      if (!this.named.isEmpty()) {
         String textCR = Registries.ITEM.getId(itemStackF.getItem()).getPath();
         String textCS = itemStackF.getName().getString();

         for (WardenLootFilter.NamedRule namedRuleB : this.named) {
            if (namedRuleB.item().equals(textCR) && namedRuleB.name().equals(textCS)) {
               return true;
            }
         }
      }

      if (!this.custom.isEmpty()) {
         for (String textCT : this.custom) {
            if (looseMatch(itemStackF, textCT)) {
               return true;
            }
         }
      }

      if (!this.books.isEmpty() && itemStackF.isOf(Items.ENCHANTED_BOOK)) {
         ItemEnchantmentsComponent itemEnchantmentsComponentA = (ItemEnchantmentsComponent)itemStackF.get(DataComponentTypes.STORED_ENCHANTMENTS);
         if (itemEnchantmentsComponentA != null) {
            for (RegistryEntry<?> registryEntryA : itemEnchantmentsComponentA.getEnchantments()) {
               String textCU = registryEntryA.getKey().map(registryKeyA -> registryKeyA.getValue().getPath()).orElse(null);
               if (textCU != null && this.books.contains(textCU)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public boolean shouldSkip(ItemStack itemStackG) {
      boolean enabledAF = this.isListed(itemStackG);
      return this.onlyListed ? !enabledAF : enabledAF;
   }

   private Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("recoin").resolve("autowarden_loot.json");
   }

   private void load() {
      try {
         Path pathF = this.file();
         if (!Files.exists(pathF)) {
            this.resetToDefaults();
            return;
         }

         JsonObject jsonObjectP = JsonParser.parseString(Files.readString(pathF, StandardCharsets.UTF_8)).getAsJsonObject();
         this.onlyListed = jsonObjectP.has("onlyListed") && jsonObjectP.get("onlyListed").getAsBoolean();
         this.items.clear();
         this.named.clear();
         this.books.clear();
         this.custom.clear();
         if (jsonObjectP.has("custom")) {
            for (JsonElement jsonElementA : jsonObjectP.getAsJsonArray("custom")) {
               this.custom.add(jsonElementA.getAsString());
            }
         }

         if (jsonObjectP.has("items")) {
            for (JsonElement jsonElementB : jsonObjectP.getAsJsonArray("items")) {
               this.items.add(jsonElementB.getAsString());
            }
         }

         if (jsonObjectP.has("named")) {
            for (JsonElement jsonElementC : jsonObjectP.getAsJsonArray("named")) {
               JsonObject jsonObjectQ = jsonElementC.getAsJsonObject();
               this.named.add(new WardenLootFilter.NamedRule(jsonObjectQ.get("item").getAsString(), jsonObjectQ.get("name").getAsString()));
            }
         }

         if (jsonObjectP.has("books")) {
            for (JsonElement jsonElementD : jsonObjectP.getAsJsonArray("books")) {
               this.books.add(jsonElementD.getAsString());
            }
         }
      } catch (Exception exceptionL) {
         this.resetToDefaults();
      }
   }

   private void save() {
      try {
         Path pathG = this.file();
         Files.createDirectories(pathG.getParent());
         JsonObject jsonObjectR = new JsonObject();
         jsonObjectR.addProperty("onlyListed", this.onlyListed);
         JsonArray jsonArrayA = new JsonArray();

         for (String textCV : this.items) {
            jsonArrayA.add(textCV);
         }

         jsonObjectR.add("items", jsonArrayA);
         JsonArray jsonArrayB = new JsonArray();

         for (WardenLootFilter.NamedRule namedRuleC : this.named) {
            JsonObject jsonObjectS = new JsonObject();
            jsonObjectS.addProperty("item", namedRuleC.item());
            jsonObjectS.addProperty("name", namedRuleC.name());
            jsonArrayB.add(jsonObjectS);
         }

         jsonObjectR.add("named", jsonArrayB);
         JsonArray jsonArrayC = new JsonArray();

         for (String textCW : this.books) {
            jsonArrayC.add(textCW);
         }

         jsonObjectR.add("books", jsonArrayC);
         JsonArray jsonArrayD = new JsonArray();

         for (String textCX : this.custom) {
            jsonArrayD.add(textCX);
         }

         jsonObjectR.add("custom", jsonArrayD);
         Files.writeString(pathG, jsonObjectR.toString(), StandardCharsets.UTF_8);
      } catch (Exception var9) {
      }
   }

   private WardenLootFilter() {
   }

   public record NamedRule(String item, String name) {
   }
}
