package ru.recoin.common.util.mining;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.SlabBlock;

public final class BaseFinderTarget {
   private final String id;
   private final String displayName;
   private final String searchText;
   private final BaseFinderTarget.Kind kind;
   private final int score;
   private final Block block;
   private final EntityType<?> entityType;
   private final BaseFinderTarget.Special special;
   private final Item iconItem;
   private final Set<Block> blockGroup;
   private static Map<String, BaseFinderTarget> cachedTargetsById;
   private static Map<Block, BaseFinderTarget> cachedTargetsByBlock;
   private static Map<EntityType<?>, BaseFinderTarget> cachedTargetsByEntityType;
   private static List<BaseFinderTarget> cachedAllTargets;
   private static final Map<String, Integer> scoresByRegistryId = createScores();
   private static final Map<String, Item> blockIconOverrides = createBlockIconOverrides();
   private static final String SCORE_REGISTRY_ID_BEACON = "minecraft:beacon";
   private static final String SCORE_REGISTRY_ID_SHULKER_BOX = "minecraft:shulker_box";
   private static final String SCORE_REGISTRY_ID_RESPAWN_ANCHOR = "minecraft:respawn_anchor";
   private static final String SCORE_REGISTRY_ID_LODESTONE = "minecraft:lodestone";
   private static final String SCORE_REGISTRY_ID_END_PORTAL_FRAME = "minecraft:end_portal_frame";
   private static final String SCORE_REGISTRY_ID_ENCHANTING_TABLE = "minecraft:enchanting_table";
   private static final String SCORE_REGISTRY_ID_ENDER_CHEST = "minecraft:ender_chest";
   private static final String SCORE_REGISTRY_ID_BREWING_STAND = "minecraft:brewing_stand";
   private static final String SCORE_REGISTRY_ID_CONDUIT = "minecraft:conduit";
   private static final String SCORE_REGISTRY_ID_SPAWNER = "minecraft:spawner";
   private static final String SCORE_REGISTRY_ID_HOPPER = "minecraft:hopper";
   private static final String SCORE_REGISTRY_ID_CHEST = "minecraft:chest";
   private static final String SCORE_REGISTRY_ID_TRAPPED_CHEST = "minecraft:trapped_chest";
   private static final String SCORE_REGISTRY_ID_BARREL = "minecraft:barrel";
   private static final String SCORE_REGISTRY_ID_FURNACE = "minecraft:furnace";
   private static final String SCORE_REGISTRY_ID_CRAFTING_TABLE = "minecraft:crafting_table";
   private static final String SCORE_REGISTRY_ID_ANVIL = "minecraft:anvil";
   private static final String SCORE_REGISTRY_ID_BOOKSHELF = "minecraft:bookshelf";
   private static final String SCORE_REGISTRY_ID_SPONGE = "minecraft:sponge";
   private static final String SCORE_REGISTRY_ID_SLIME_BLOCK = "minecraft:slime_block";
   private static final String SCORE_REGISTRY_ID_HONEY_BLOCK = "minecraft:honey_block";
   private static final String SCORE_REGISTRY_ID_OBSERVER = "minecraft:observer";
   private static final String SCORE_REGISTRY_ID_PISTON = "minecraft:piston";
   private static final String SCORE_REGISTRY_ID_STICKY_PISTON = "minecraft:sticky_piston";
   private static final String SCORE_REGISTRY_ID_IRON_DOOR = "minecraft:iron_door";
   private static final String SCORE_REGISTRY_ID_IRON_BARS = "minecraft:iron_bars";
   private static final String SCORE_REGISTRY_ID_TNT = "minecraft:tnt";
   private static final String SCORE_REGISTRY_ID_DIAMOND_BLOCK = "minecraft:diamond_block";
   private static final String SCORE_REGISTRY_ID_EMERALD_BLOCK = "minecraft:emerald_block";
   private static final String SCORE_REGISTRY_ID_NETHERITE_BLOCK = "minecraft:netherite_block";
   private static final String SCORE_REGISTRY_ID_GOLD_BLOCK = "minecraft:gold_block";
   private static final String SCORE_REGISTRY_ID_IRON_BLOCK = "minecraft:iron_block";
   private static final String SCORE_REGISTRY_ID_NETHER_PORTAL = "minecraft:nether_portal";
   private static final String SCORE_REGISTRY_ID_PLAYER = "minecraft:player";
   private static final String SCORE_REGISTRY_ID_VILLAGER = "minecraft:villager";
   private static final String SCORE_REGISTRY_ID_IRON_GOLEM = "minecraft:iron_golem";
   private static final String SCORE_REGISTRY_ID_SNOW_GOLEM = "minecraft:snow_golem";
   private static final String SCORE_REGISTRY_ID_ARMOR_STAND = "minecraft:armor_stand";
   private static final String SCORE_REGISTRY_ID_ITEM_FRAME = "minecraft:item_frame";
   private static final String SCORE_REGISTRY_ID_CAT = "minecraft:cat";
   private static final String SCORE_REGISTRY_ID_PARROT = "minecraft:parrot";
   private static final String SCORE_REGISTRY_ID_WOLF = "minecraft:wolf";
   private static final String SCORE_REGISTRY_ID_ITEM = "minecraft:item";
   private static final String SCORE_REGISTRY_ID_MINECART = "minecraft:minecart";
   private static final String SCORE_REGISTRY_ID_CHEST_MINECART = "minecraft:chest_minecart";
   private static final String SCORE_REGISTRY_ID_HOPPER_MINECART = "minecraft:hopper_minecart";
   private static final String SLAB_GROUP_ID = "g:slabs";
   private static final String SLAB_GROUP_DISPLAY_NAME = "Полублоки";
   private static final String POTTED_BLOCK_PREFIX = "potted_";
   private static final String ATTACHED_BLOCK_TEST_PREFIX = "attached_";
   private static final String ATTACHED_BLOCK_STRIP_PREFIX = "attached_";
   private static final String WALL_BLOCK_TEST_FRAGMENT = "_wall_";
   private static final String WALL_BLOCK_REPLACE_FRAGMENT = "_wall_";
   private static final String WALL_BLOCK_REPLACEMENT = "_";
   private static final String WALL_TORCH_PATH = "wall_torch";
   private static final String TORCH_ITEM_PATH = "torch";
   private static final String ICON_BLOCK_PATH_END_PORTAL = "end_portal";
   private static final String ICON_BLOCK_PATH_END_GATEWAY = "end_gateway";
   private static final String ICON_BLOCK_PATH_NETHER_PORTAL = "nether_portal";
   private static final String ICON_BLOCK_PATH_FIRE = "fire";
   private static final String ICON_BLOCK_PATH_SOUL_FIRE = "soul_fire";
   private static final String ICON_BLOCK_PATH_WATER = "water";
   private static final String ICON_BLOCK_PATH_LAVA = "lava";
   private static final String ICON_BLOCK_PATH_BUBBLE_COLUMN = "bubble_column";
   private static final String ICON_BLOCK_PATH_POWDER_SNOW = "powder_snow";
   private static final String ICON_BLOCK_PATH_FROSTED_ICE = "frosted_ice";
   private static final String ICON_BLOCK_PATH_PISTON_HEAD = "piston_head";
   private static final String ICON_BLOCK_PATH_REDSTONE_WIRE = "redstone_wire";
   private static final String ICON_BLOCK_PATH_TRIPWIRE = "tripwire";
   private static final String ICON_BLOCK_PATH_WHEAT = "wheat";
   private static final String ICON_BLOCK_PATH_CARROTS = "carrots";
   private static final String ICON_BLOCK_PATH_POTATOES = "potatoes";
   private static final String ICON_BLOCK_PATH_BEETROOTS = "beetroots";
   private static final String ICON_BLOCK_PATH_MELON_STEM = "melon_stem";
   private static final String ICON_BLOCK_PATH_PUMPKIN_STEM = "pumpkin_stem";
   private static final String ICON_BLOCK_PATH_TORCHFLOWER_CROP = "torchflower_crop";
   private static final String ICON_BLOCK_PATH_PITCHER_CROP = "pitcher_crop";
   private static final String ICON_BLOCK_PATH_COCOA = "cocoa";
   private static final String ICON_BLOCK_PATH_CAVE_VINES = "cave_vines";
   private static final String ICON_BLOCK_PATH_CAVE_VINES_PLANT = "cave_vines_plant";
   private static final String ICON_BLOCK_PATH_SWEET_BERRY_BUSH = "sweet_berry_bush";
   private static final String ICON_BLOCK_PATH_BAMBOO_SAPLING = "bamboo_sapling";
   private static final String ICON_BLOCK_PATH_KELP_PLANT = "kelp_plant";
   private static final String ICON_BLOCK_PATH_TALL_SEAGRASS = "tall_seagrass";
   private static final String ICON_BLOCK_PATH_BIG_DRIPLEAF_STEM = "big_dripleaf_stem";
   private static final String ICON_BLOCK_PATH_WEEPING_VINES_PLANT = "weeping_vines_plant";
   private static final String ICON_BLOCK_PATH_TWISTING_VINES_PLANT = "twisting_vines_plant";
   private static final String ICON_BLOCK_PATH_NETHER_WART = "nether_wart";
   private static final String ICON_BLOCK_PATH_SUGAR_CANE = "sugar_cane";
   private static final String ICON_BLOCK_PATH_DEAD_BUSH = "dead_bush";
   private static final String DEFAULT_TARGET_ID_CHARGED_CREEPER = "s:CHARGED_CREEPER";
   private static final String DEFAULT_TARGET_ID_SHULKER_BOX = "b:minecraft:shulker_box";
   private static final String DEFAULT_TARGET_ID_BEACON = "b:minecraft:beacon";
   private static final String DEFAULT_TARGET_ID_ENDER_CHEST = "b:minecraft:ender_chest";
   private static final String DEFAULT_TARGET_ID_CHEST = "b:minecraft:chest";
   private static final String DEFAULT_TARGET_ID_TRAPPED_CHEST = "b:minecraft:trapped_chest";
   private static final String DEFAULT_TARGET_ID_BARREL = "b:minecraft:barrel";
   private static final String DEFAULT_TARGET_ID_BREWING_STAND = "b:minecraft:brewing_stand";
   private static final String DEFAULT_TARGET_ID_ENCHANTING_TABLE = "b:minecraft:enchanting_table";
   private static final String DEFAULT_TARGET_ID_HOPPER = "b:minecraft:hopper";
   private static final String DEFAULT_TARGET_ID_RESPAWN_ANCHOR = "b:minecraft:respawn_anchor";
   private static final String DEFAULT_TARGET_ID_LODESTONE = "b:minecraft:lodestone";
   private static final String DEFAULT_TARGET_ID_CONDUIT = "b:minecraft:conduit";
   private static final String DEFAULT_TARGET_ID_NETHER_PORTAL = "b:minecraft:nether_portal";
   private static final String DEFAULT_TARGET_ID_END_PORTAL_FRAME = "b:minecraft:end_portal_frame";
   private static final String DEFAULT_TARGET_ID_CRAFTING_TABLE = "b:minecraft:crafting_table";
   private static final String DEFAULT_TARGET_ID_ANVIL = "b:minecraft:anvil";
   private static final String DEFAULT_TARGET_ID_BOOKSHELF = "b:minecraft:bookshelf";
   private static final String DEFAULT_TARGET_ID_SPONGE = "b:minecraft:sponge";
   private static final String DEFAULT_TARGET_ID_IRON_DOOR = "b:minecraft:iron_door";
   private static final String DEFAULT_TARGET_ID_TNT = "b:minecraft:tnt";
   private static final String DEFAULT_TARGET_ID_DIAMOND_BLOCK = "b:minecraft:diamond_block";
   private static final String DEFAULT_TARGET_ID_NETHERITE_BLOCK = "b:minecraft:netherite_block";
   private static final String DEFAULT_TARGET_ID_PLAYER = "e:minecraft:player";
   private static final String DEFAULT_TARGET_ID_VILLAGER = "e:minecraft:villager";
   private static final String DEFAULT_TARGET_ID_IRON_GOLEM = "e:minecraft:iron_golem";
   private static final String DEFAULT_TARGET_ID_SNOW_GOLEM = "e:minecraft:snow_golem";
   private static final String DEFAULT_TARGET_ID_ARMOR_STAND = "e:minecraft:armor_stand";
   private static final String DEFAULT_TARGET_ID_ITEM_FRAME = "e:minecraft:item_frame";
   private static final String DEFAULT_TARGET_ID_CAT = "e:minecraft:cat";
   private static final String DEFAULT_TARGET_ID_PARROT = "e:minecraft:parrot";
   private static final String DEFAULT_TARGET_ID_WOLF = "e:minecraft:wolf";
   private static final String DEFAULT_TARGET_ID_CHEST_MINECART = "e:minecraft:chest_minecart";
   private static final String DEFAULT_TARGET_ID_HOPPER_MINECART = "e:minecraft:hopper_minecart";
   private static final String LEGACY_ALIAS_SHULKER_BOX = "SHULKER_BOX";
   private static final String LEGACY_ALIAS_BEACON = "BEACON";
   private static final String LEGACY_ALIAS_ENDER_CHEST = "ENDER_CHEST";
   private static final String LEGACY_ALIAS_CHEST = "CHEST";
   private static final String LEGACY_ALIAS_BARREL = "BARREL";
   private static final String LEGACY_ALIAS_FURNACE = "FURNACE";
   private static final String LEGACY_ALIAS_BREWING = "BREWING";
   private static final String LEGACY_ALIAS_ENCHANT = "ENCHANT";
   private static final String LEGACY_ALIAS_HOPPER = "HOPPER";
   private static final String LEGACY_ALIAS_DISPENSER = "DISPENSER";
   private static final String LEGACY_ALIAS_SPAWNER = "SPAWNER";
   private static final String LEGACY_ALIAS_BED = "BED";
   private static final String LEGACY_ALIAS_SIGN = "SIGN";
   private static final String LEGACY_ALIAS_BANNER = "BANNER";
   private static final String LEGACY_ALIAS_CONDUIT = "CONDUIT";
   private static final String LEGACY_ALIAS_STRUCTURE = "STRUCTURE";
   private static final String LEGACY_ALIAS_GLOWSTONE = "GLOWSTONE";
   private static final String LEGACY_ALIAS_CRYING_OBSIDIAN = "CRYING_OBSIDIAN";
   private static final String LEGACY_ALIAS_NETHER_PORTAL = "NETHER_PORTAL";
   private static final String LEGACY_ALIAS_END_PORTAL = "END_PORTAL";
   private static final String LEGACY_ALIAS_OBSIDIAN = "OBSIDIAN";
   private static final String LEGACY_ALIAS_CAKE = "CAKE";
   private static final String LEGACY_ALIAS_FLOWER_POT = "FLOWER_POT";
   private static final String LEGACY_ALIAS_SUGAR_CANE = "SUGAR_CANE";
   private static final String LEGACY_ALIAS_RESPAWN_ANCHOR = "RESPAWN_ANCHOR";
   private static final String LEGACY_ALIAS_LODESTONE = "LODESTONE";
   private static final String LEGACY_ALIAS_BOOKSHELF = "BOOKSHELF";
   private static final String LEGACY_ALIAS_SPONGE = "SPONGE";
   private static final String LEGACY_ALIAS_CHARGED_CREEPER = "CHARGED_CREEPER";
   private static final String LEGACY_ALIAS_PLAYER = "PLAYER";
   private static final String LEGACY_ALIAS_DROPPED_ITEM = "DROPPED_ITEM";
   private static final String LEGACY_ALIAS_VILLAGER = "VILLAGER";
   private static final String LEGACY_ALIAS_ZOMBIE_VILLAGER = "ZOMBIE_VILLAGER";
   private static final String LEGACY_ALIAS_GOLEM = "GOLEM";
   private static final String LEGACY_ALIAS_SNOW_GOLEM = "SNOW_GOLEM";
   private static final String LEGACY_ALIAS_ARMOR_STAND = "ARMOR_STAND";
   private static final String LEGACY_ALIAS_ITEM_FRAME = "ITEM_FRAME";
   private static final String LEGACY_ALIAS_MINECART = "MINECART";
   private static final String LEGACY_ALIAS_HORSE = "HORSE";
   private static final String LEGACY_ALIAS_CAT = "CAT";
   private static final String LEGACY_ALIAS_PARROT = "PARROT";
   private static final String LEGACY_ALIAS_PET = "PET";
   private static final String LEGACY_ALIAS_FARM = "FARM";
   private static final String LEGACY_ALIAS_WITCH = "WITCH";
   private static final String LEGACY_ALIAS_SLIME = "SLIME";
   private static final String LEGACY_ALIAS_MAGMA_CUBE = "MAGMA_CUBE";
   private static final String LEGACY_ALIAS_BLAZE = "BLAZE";
   private static final String LEGACY_ALIAS_GUARDIAN = "GUARDIAN";
   private static final String LEGACY_ALIAS_SHULKER = "SHULKER";
   private static final String LEGACY_ALIAS_ENDERMITE = "ENDERMITE";
   private static final String LEGACY_ALIAS_PIGLIN = "PIGLIN";
   private static final String LEGACY_ALIAS_EVOKER = "EVOKER";
   private static final String LEGACY_ALIAS_VEX = "VEX";
   private static final String LEGACY_ALIAS_VINDICATOR = "VINDICATOR";
   private static final String LEGACY_TARGET_ID_SHULKER_BOX = "b:minecraft:shulker_box";
   private static final String LEGACY_TARGET_ID_BEACON = "b:minecraft:beacon";
   private static final String LEGACY_TARGET_ID_ENDER_CHEST = "b:minecraft:ender_chest";
   private static final String LEGACY_TARGET_ID_CHEST = "b:minecraft:chest";
   private static final String LEGACY_TARGET_ID_BARREL = "b:minecraft:barrel";
   private static final String LEGACY_TARGET_ID_FURNACE = "b:minecraft:furnace";
   private static final String LEGACY_TARGET_ID_BREWING_STAND = "b:minecraft:brewing_stand";
   private static final String LEGACY_TARGET_ID_ENCHANTING_TABLE = "b:minecraft:enchanting_table";
   private static final String LEGACY_TARGET_ID_HOPPER = "b:minecraft:hopper";
   private static final String LEGACY_TARGET_ID_DISPENSER = "b:minecraft:dispenser";
   private static final String LEGACY_TARGET_ID_SPAWNER = "b:minecraft:spawner";
   private static final String LEGACY_TARGET_ID_RED_BED = "b:minecraft:red_bed";
   private static final String LEGACY_TARGET_ID_OAK_SIGN = "b:minecraft:oak_sign";
   private static final String LEGACY_TARGET_ID_WHITE_BANNER = "b:minecraft:white_banner";
   private static final String LEGACY_TARGET_ID_CONDUIT = "b:minecraft:conduit";
   private static final String LEGACY_TARGET_ID_STRUCTURE_BLOCK = "b:minecraft:structure_block";
   private static final String LEGACY_TARGET_ID_GLOWSTONE = "b:minecraft:glowstone";
   private static final String LEGACY_TARGET_ID_CRYING_OBSIDIAN = "b:minecraft:crying_obsidian";
   private static final String LEGACY_TARGET_ID_NETHER_PORTAL = "b:minecraft:nether_portal";
   private static final String LEGACY_TARGET_ID_END_PORTAL_FRAME = "b:minecraft:end_portal_frame";
   private static final String LEGACY_TARGET_ID_OBSIDIAN = "b:minecraft:obsidian";
   private static final String LEGACY_TARGET_ID_CAKE = "b:minecraft:cake";
   private static final String LEGACY_TARGET_ID_FLOWER_POT = "b:minecraft:flower_pot";
   private static final String LEGACY_TARGET_ID_SUGAR_CANE = "b:minecraft:sugar_cane";
   private static final String LEGACY_TARGET_ID_RESPAWN_ANCHOR = "b:minecraft:respawn_anchor";
   private static final String LEGACY_TARGET_ID_LODESTONE = "b:minecraft:lodestone";
   private static final String LEGACY_TARGET_ID_BOOKSHELF = "b:minecraft:bookshelf";
   private static final String LEGACY_TARGET_ID_SPONGE = "b:minecraft:sponge";
   private static final String LEGACY_TARGET_ID_CHARGED_CREEPER = "s:CHARGED_CREEPER";
   private static final String LEGACY_TARGET_ID_PLAYER = "e:minecraft:player";
   private static final String LEGACY_TARGET_ID_ITEM = "e:minecraft:item";
   private static final String LEGACY_TARGET_ID_VILLAGER = "e:minecraft:villager";
   private static final String LEGACY_TARGET_ID_ZOMBIE_VILLAGER = "e:minecraft:zombie_villager";
   private static final String LEGACY_TARGET_ID_IRON_GOLEM = "e:minecraft:iron_golem";
   private static final String LEGACY_TARGET_ID_SNOW_GOLEM = "e:minecraft:snow_golem";
   private static final String LEGACY_TARGET_ID_ARMOR_STAND = "e:minecraft:armor_stand";
   private static final String LEGACY_TARGET_ID_ITEM_FRAME = "e:minecraft:item_frame";
   private static final String LEGACY_TARGET_ID_MINECART = "e:minecraft:minecart";
   private static final String LEGACY_TARGET_ID_HORSE = "e:minecraft:horse";
   private static final String LEGACY_TARGET_ID_CAT = "e:minecraft:cat";
   private static final String LEGACY_TARGET_ID_PARROT = "e:minecraft:parrot";
   private static final String LEGACY_TARGET_ID_WOLF = "e:minecraft:wolf";
   private static final String LEGACY_TARGET_ID_COW = "e:minecraft:cow";
   private static final String LEGACY_TARGET_ID_WITCH = "e:minecraft:witch";
   private static final String LEGACY_TARGET_ID_SLIME = "e:minecraft:slime";
   private static final String LEGACY_TARGET_ID_MAGMA_CUBE = "e:minecraft:magma_cube";
   private static final String LEGACY_TARGET_ID_BLAZE = "e:minecraft:blaze";
   private static final String LEGACY_TARGET_ID_GUARDIAN = "e:minecraft:guardian";
   private static final String LEGACY_TARGET_ID_SHULKER = "e:minecraft:shulker";
   private static final String LEGACY_TARGET_ID_ENDERMITE = "e:minecraft:endermite";
   private static final String LEGACY_TARGET_ID_PIGLIN = "e:minecraft:piglin";
   private static final String LEGACY_TARGET_ID_EVOKER = "e:minecraft:evoker";
   private static final String LEGACY_TARGET_ID_VEX = "e:minecraft:vex";
   private static final String LEGACY_TARGET_ID_VINDICATOR = "e:minecraft:vindicator";

   public static String[] defaultTargetIds() {
      return new String[]{
         DEFAULT_TARGET_ID_CHARGED_CREEPER,
         DEFAULT_TARGET_ID_SHULKER_BOX,
         DEFAULT_TARGET_ID_BEACON,
         DEFAULT_TARGET_ID_ENDER_CHEST,
         DEFAULT_TARGET_ID_CHEST,
         DEFAULT_TARGET_ID_TRAPPED_CHEST,
         DEFAULT_TARGET_ID_BARREL,
         DEFAULT_TARGET_ID_BREWING_STAND,
         DEFAULT_TARGET_ID_ENCHANTING_TABLE,
         DEFAULT_TARGET_ID_HOPPER,
         DEFAULT_TARGET_ID_RESPAWN_ANCHOR,
         DEFAULT_TARGET_ID_LODESTONE,
         DEFAULT_TARGET_ID_CONDUIT,
         DEFAULT_TARGET_ID_NETHER_PORTAL,
         DEFAULT_TARGET_ID_END_PORTAL_FRAME,
         DEFAULT_TARGET_ID_CRAFTING_TABLE,
         DEFAULT_TARGET_ID_ANVIL,
         DEFAULT_TARGET_ID_BOOKSHELF,
         DEFAULT_TARGET_ID_SPONGE,
         DEFAULT_TARGET_ID_IRON_DOOR,
         DEFAULT_TARGET_ID_TNT,
         DEFAULT_TARGET_ID_DIAMOND_BLOCK,
         DEFAULT_TARGET_ID_NETHERITE_BLOCK,
         DEFAULT_TARGET_ID_PLAYER,
         DEFAULT_TARGET_ID_VILLAGER,
         DEFAULT_TARGET_ID_IRON_GOLEM,
         DEFAULT_TARGET_ID_SNOW_GOLEM,
         DEFAULT_TARGET_ID_ARMOR_STAND,
         DEFAULT_TARGET_ID_ITEM_FRAME,
         DEFAULT_TARGET_ID_CAT,
         DEFAULT_TARGET_ID_PARROT,
         DEFAULT_TARGET_ID_WOLF,
         DEFAULT_TARGET_ID_CHEST_MINECART,
         DEFAULT_TARGET_ID_HOPPER_MINECART
      };
   }

   private static String translatedName(String translationKey) {
      try {
         String translatedName = Text.translatable(translationKey).getString();
         if (translatedName != null && !translatedName.isBlank() && !translatedName.equals(translationKey)) {
            return translatedName;
         }
      } catch (Throwable ignoredTranslationFailure) {
      }

      int lastSeparator = translationKey.lastIndexOf(46);
      return lastSeparator < 0 ? translationKey : translationKey.substring(lastSeparator + 1);
   }

   public Block block() {
      return this.block;
   }

   public BaseFinderTarget.Special special() {
      return this.special;
   }

   public static BaseFinderTarget forEntityType(EntityType<?> entityType) {
      initializeCatalog();
      return cachedTargetsByEntityType.get(entityType);
   }

   public boolean matchesEntity(Entity entity) {
      return this.special != BaseFinderTarget.Special.CHARGED_CREEPER
         ? true
         : entity instanceof CreeperEntity creeper && creeper.isCharged();
   }

   public EntityType<?> entityType() {
      return this.entityType;
   }

   private BaseFinderTarget(
      String id,
      String displayName,
      BaseFinderTarget.Kind kind,
      int score,
      Block block,
      EntityType<?> entityType,
      BaseFinderTarget.Special special,
      Item iconItem,
      Set<Block> blockGroup
   ) {
      this.blockGroup = blockGroup;
      this.id = id;
      this.displayName = displayName;
      this.kind = kind;
      this.score = score;
      this.block = block;
      this.entityType = entityType;
      this.special = special;
      this.iconItem = iconItem;
      this.searchText = (displayName + " " + id).toLowerCase(Locale.ROOT);
   }

   private static Map<String, Item> createBlockIconOverrides() {
      Map<String, Item> icons = new HashMap<>();
      icons.put(ICON_BLOCK_PATH_END_PORTAL, Items.END_PORTAL_FRAME);
      icons.put(ICON_BLOCK_PATH_END_GATEWAY, Items.ENDER_EYE);
      icons.put(ICON_BLOCK_PATH_NETHER_PORTAL, Items.OBSIDIAN);
      icons.put(ICON_BLOCK_PATH_FIRE, Items.FLINT_AND_STEEL);
      icons.put(ICON_BLOCK_PATH_SOUL_FIRE, Items.SOUL_SOIL);
      icons.put(ICON_BLOCK_PATH_WATER, Items.WATER_BUCKET);
      icons.put(ICON_BLOCK_PATH_LAVA, Items.LAVA_BUCKET);
      icons.put(ICON_BLOCK_PATH_BUBBLE_COLUMN, Items.WATER_BUCKET);
      icons.put(ICON_BLOCK_PATH_POWDER_SNOW, Items.POWDER_SNOW_BUCKET);
      icons.put(ICON_BLOCK_PATH_FROSTED_ICE, Items.ICE);
      icons.put(ICON_BLOCK_PATH_PISTON_HEAD, Items.PISTON);
      icons.put(ICON_BLOCK_PATH_REDSTONE_WIRE, Items.REDSTONE);
      icons.put(ICON_BLOCK_PATH_TRIPWIRE, Items.STRING);
      icons.put(ICON_BLOCK_PATH_WHEAT, Items.WHEAT_SEEDS);
      icons.put(ICON_BLOCK_PATH_CARROTS, Items.CARROT);
      icons.put(ICON_BLOCK_PATH_POTATOES, Items.POTATO);
      icons.put(ICON_BLOCK_PATH_BEETROOTS, Items.BEETROOT_SEEDS);
      icons.put(ICON_BLOCK_PATH_MELON_STEM, Items.MELON_SEEDS);
      icons.put(ICON_BLOCK_PATH_PUMPKIN_STEM, Items.PUMPKIN_SEEDS);
      icons.put(ICON_BLOCK_PATH_TORCHFLOWER_CROP, Items.TORCHFLOWER_SEEDS);
      icons.put(ICON_BLOCK_PATH_PITCHER_CROP, Items.PITCHER_POD);
      icons.put(ICON_BLOCK_PATH_COCOA, Items.COCOA_BEANS);
      icons.put(ICON_BLOCK_PATH_CAVE_VINES, Items.GLOW_BERRIES);
      icons.put(ICON_BLOCK_PATH_CAVE_VINES_PLANT, Items.GLOW_BERRIES);
      icons.put(ICON_BLOCK_PATH_SWEET_BERRY_BUSH, Items.SWEET_BERRIES);
      icons.put(ICON_BLOCK_PATH_BAMBOO_SAPLING, Items.BAMBOO);
      icons.put(ICON_BLOCK_PATH_KELP_PLANT, Items.KELP);
      icons.put(ICON_BLOCK_PATH_TALL_SEAGRASS, Items.SEAGRASS);
      icons.put(ICON_BLOCK_PATH_BIG_DRIPLEAF_STEM, Items.BIG_DRIPLEAF);
      icons.put(ICON_BLOCK_PATH_WEEPING_VINES_PLANT, Items.WEEPING_VINES);
      icons.put(ICON_BLOCK_PATH_TWISTING_VINES_PLANT, Items.TWISTING_VINES);
      icons.put(ICON_BLOCK_PATH_NETHER_WART, Items.NETHER_WART);
      icons.put(ICON_BLOCK_PATH_SUGAR_CANE, Items.SUGAR_CANE);
      icons.put(ICON_BLOCK_PATH_DEAD_BUSH, Items.DEAD_BUSH);
      return icons;
   }

   public String id() {
      return this.id;
   }

   public static List<BaseFinderTarget> search(String query, int limit) {
      initializeCatalog();
      String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
      if (normalizedQuery.isEmpty()) {
         return List.of();
      }

      List<BaseFinderTarget> matches = new ArrayList<>();

      for (BaseFinderTarget target : cachedAllTargets) {
         if (target.searchText.contains(normalizedQuery)) {
            matches.add(target);
         }
      }

      matches.sort(
         Comparator.<BaseFinderTarget>comparingInt(
               target -> target.displayName.toLowerCase(Locale.ROOT).startsWith(normalizedQuery) ? 0 : 1
            )
            .thenComparingInt(target -> -target.score)
            .thenComparing(target -> target.displayName)
      );
      return matches.size() > limit
         ? new ArrayList<>(matches.subList(0, limit))
         : matches;
   }

   private static Map<String, Integer> createScores() {
      Map<String, Integer> scores = new HashMap<>();
      scores.put(SCORE_REGISTRY_ID_BEACON, 12);
      scores.put(SCORE_REGISTRY_ID_SHULKER_BOX, 10);
      scores.put(SCORE_REGISTRY_ID_RESPAWN_ANCHOR, 12);
      scores.put(SCORE_REGISTRY_ID_LODESTONE, 10);
      scores.put(SCORE_REGISTRY_ID_END_PORTAL_FRAME, 12);
      scores.put(SCORE_REGISTRY_ID_ENCHANTING_TABLE, 7);
      scores.put(SCORE_REGISTRY_ID_ENDER_CHEST, 6);
      scores.put(SCORE_REGISTRY_ID_BREWING_STAND, 6);
      scores.put(SCORE_REGISTRY_ID_CONDUIT, 9);
      scores.put(SCORE_REGISTRY_ID_SPAWNER, 5);
      scores.put(SCORE_REGISTRY_ID_HOPPER, 4);
      scores.put(SCORE_REGISTRY_ID_CHEST, 3);
      scores.put(SCORE_REGISTRY_ID_TRAPPED_CHEST, 4);
      scores.put(SCORE_REGISTRY_ID_BARREL, 3);
      scores.put(SCORE_REGISTRY_ID_FURNACE, 2);
      scores.put(SCORE_REGISTRY_ID_CRAFTING_TABLE, 4);
      scores.put(SCORE_REGISTRY_ID_ANVIL, 5);
      scores.put(SCORE_REGISTRY_ID_BOOKSHELF, 5);
      scores.put(SCORE_REGISTRY_ID_SPONGE, 8);
      scores.put(SCORE_REGISTRY_ID_SLIME_BLOCK, 7);
      scores.put(SCORE_REGISTRY_ID_HONEY_BLOCK, 7);
      scores.put(SCORE_REGISTRY_ID_OBSERVER, 6);
      scores.put(SCORE_REGISTRY_ID_PISTON, 5);
      scores.put(SCORE_REGISTRY_ID_STICKY_PISTON, 6);
      scores.put(SCORE_REGISTRY_ID_IRON_DOOR, 6);
      scores.put(SCORE_REGISTRY_ID_IRON_BARS, 5);
      scores.put(SCORE_REGISTRY_ID_TNT, 7);
      scores.put(SCORE_REGISTRY_ID_DIAMOND_BLOCK, 9);
      scores.put(SCORE_REGISTRY_ID_EMERALD_BLOCK, 9);
      scores.put(SCORE_REGISTRY_ID_NETHERITE_BLOCK, 12);
      scores.put(SCORE_REGISTRY_ID_GOLD_BLOCK, 8);
      scores.put(SCORE_REGISTRY_ID_IRON_BLOCK, 7);
      scores.put(SCORE_REGISTRY_ID_NETHER_PORTAL, 8);
      scores.put(SCORE_REGISTRY_ID_PLAYER, 12);
      scores.put(SCORE_REGISTRY_ID_VILLAGER, 6);
      scores.put(SCORE_REGISTRY_ID_IRON_GOLEM, 8);
      scores.put(SCORE_REGISTRY_ID_SNOW_GOLEM, 8);
      scores.put(SCORE_REGISTRY_ID_ARMOR_STAND, 7);
      scores.put(SCORE_REGISTRY_ID_ITEM_FRAME, 6);
      scores.put(SCORE_REGISTRY_ID_CAT, 6);
      scores.put(SCORE_REGISTRY_ID_PARROT, 6);
      scores.put(SCORE_REGISTRY_ID_WOLF, 5);
      scores.put(SCORE_REGISTRY_ID_ITEM, 5);
      scores.put(SCORE_REGISTRY_ID_MINECART, 5);
      scores.put(SCORE_REGISTRY_ID_CHEST_MINECART, 7);
      scores.put(SCORE_REGISTRY_ID_HOPPER_MINECART, 7);
      return scores;
   }

   public static BaseFinderTarget forBlock(Block block) {
      initializeCatalog();
      return cachedTargetsByBlock.get(block);
   }

   public static String resolveLegacyId(String legacyId) {
      return switch (legacyId) {
         case LEGACY_ALIAS_SHULKER_BOX -> LEGACY_TARGET_ID_SHULKER_BOX;
         case LEGACY_ALIAS_BEACON -> LEGACY_TARGET_ID_BEACON;
         case LEGACY_ALIAS_ENDER_CHEST -> LEGACY_TARGET_ID_ENDER_CHEST;
         case LEGACY_ALIAS_CHEST -> LEGACY_TARGET_ID_CHEST;
         case LEGACY_ALIAS_BARREL -> LEGACY_TARGET_ID_BARREL;
         case LEGACY_ALIAS_FURNACE -> LEGACY_TARGET_ID_FURNACE;
         case LEGACY_ALIAS_BREWING -> LEGACY_TARGET_ID_BREWING_STAND;
         case LEGACY_ALIAS_ENCHANT -> LEGACY_TARGET_ID_ENCHANTING_TABLE;
         case LEGACY_ALIAS_HOPPER -> LEGACY_TARGET_ID_HOPPER;
         case LEGACY_ALIAS_DISPENSER -> LEGACY_TARGET_ID_DISPENSER;
         case LEGACY_ALIAS_SPAWNER -> LEGACY_TARGET_ID_SPAWNER;
         case LEGACY_ALIAS_BED -> LEGACY_TARGET_ID_RED_BED;
         case LEGACY_ALIAS_SIGN -> LEGACY_TARGET_ID_OAK_SIGN;
         case LEGACY_ALIAS_BANNER -> LEGACY_TARGET_ID_WHITE_BANNER;
         case LEGACY_ALIAS_CONDUIT -> LEGACY_TARGET_ID_CONDUIT;
         case LEGACY_ALIAS_STRUCTURE -> LEGACY_TARGET_ID_STRUCTURE_BLOCK;
         case LEGACY_ALIAS_GLOWSTONE -> LEGACY_TARGET_ID_GLOWSTONE;
         case LEGACY_ALIAS_CRYING_OBSIDIAN -> LEGACY_TARGET_ID_CRYING_OBSIDIAN;
         case LEGACY_ALIAS_NETHER_PORTAL -> LEGACY_TARGET_ID_NETHER_PORTAL;
         case LEGACY_ALIAS_END_PORTAL -> LEGACY_TARGET_ID_END_PORTAL_FRAME;
         case LEGACY_ALIAS_OBSIDIAN -> LEGACY_TARGET_ID_OBSIDIAN;
         case LEGACY_ALIAS_CAKE -> LEGACY_TARGET_ID_CAKE;
         case LEGACY_ALIAS_FLOWER_POT -> LEGACY_TARGET_ID_FLOWER_POT;
         case LEGACY_ALIAS_SUGAR_CANE -> LEGACY_TARGET_ID_SUGAR_CANE;
         case LEGACY_ALIAS_RESPAWN_ANCHOR -> LEGACY_TARGET_ID_RESPAWN_ANCHOR;
         case LEGACY_ALIAS_LODESTONE -> LEGACY_TARGET_ID_LODESTONE;
         case LEGACY_ALIAS_BOOKSHELF -> LEGACY_TARGET_ID_BOOKSHELF;
         case LEGACY_ALIAS_SPONGE -> LEGACY_TARGET_ID_SPONGE;
         case LEGACY_ALIAS_CHARGED_CREEPER -> LEGACY_TARGET_ID_CHARGED_CREEPER;
         case LEGACY_ALIAS_PLAYER -> LEGACY_TARGET_ID_PLAYER;
         case LEGACY_ALIAS_DROPPED_ITEM -> LEGACY_TARGET_ID_ITEM;
         case LEGACY_ALIAS_VILLAGER -> LEGACY_TARGET_ID_VILLAGER;
         case LEGACY_ALIAS_ZOMBIE_VILLAGER -> LEGACY_TARGET_ID_ZOMBIE_VILLAGER;
         case LEGACY_ALIAS_GOLEM -> LEGACY_TARGET_ID_IRON_GOLEM;
         case LEGACY_ALIAS_SNOW_GOLEM -> LEGACY_TARGET_ID_SNOW_GOLEM;
         case LEGACY_ALIAS_ARMOR_STAND -> LEGACY_TARGET_ID_ARMOR_STAND;
         case LEGACY_ALIAS_ITEM_FRAME -> LEGACY_TARGET_ID_ITEM_FRAME;
         case LEGACY_ALIAS_MINECART -> LEGACY_TARGET_ID_MINECART;
         case LEGACY_ALIAS_HORSE -> LEGACY_TARGET_ID_HORSE;
         case LEGACY_ALIAS_CAT -> LEGACY_TARGET_ID_CAT;
         case LEGACY_ALIAS_PARROT -> LEGACY_TARGET_ID_PARROT;
         case LEGACY_ALIAS_PET -> LEGACY_TARGET_ID_WOLF;
         case LEGACY_ALIAS_FARM -> LEGACY_TARGET_ID_COW;
         case LEGACY_ALIAS_WITCH -> LEGACY_TARGET_ID_WITCH;
         case LEGACY_ALIAS_SLIME -> LEGACY_TARGET_ID_SLIME;
         case LEGACY_ALIAS_MAGMA_CUBE -> LEGACY_TARGET_ID_MAGMA_CUBE;
         case LEGACY_ALIAS_BLAZE -> LEGACY_TARGET_ID_BLAZE;
         case LEGACY_ALIAS_GUARDIAN -> LEGACY_TARGET_ID_GUARDIAN;
         case LEGACY_ALIAS_SHULKER -> LEGACY_TARGET_ID_SHULKER;
         case LEGACY_ALIAS_ENDERMITE -> LEGACY_TARGET_ID_ENDERMITE;
         case LEGACY_ALIAS_PIGLIN -> LEGACY_TARGET_ID_PIGLIN;
         case LEGACY_ALIAS_EVOKER -> LEGACY_TARGET_ID_EVOKER;
         case LEGACY_ALIAS_VEX -> LEGACY_TARGET_ID_VEX;
         case LEGACY_ALIAS_VINDICATOR -> LEGACY_TARGET_ID_VINDICATOR;
         default -> null;
      };
   }

   private static synchronized void initializeCatalog() {
      if (cachedTargetsById == null) {
         Map<String, BaseFinderTarget> targetsById = new LinkedHashMap<>();
         Map<Block, BaseFinderTarget> targetsByBlock = new HashMap<>();
         Map<EntityType<?>, BaseFinderTarget> targetsByEntityType = new HashMap<>();
         List<BaseFinderTarget> allTargets = new ArrayList<>();

         for (BaseFinderTarget.Special special : BaseFinderTarget.Special.values()) {
            BaseFinderTarget target = new BaseFinderTarget(
               "s:" + special.name(),
               special.displayName,
               BaseFinderTarget.Kind.SPECIAL,
               special.score,
               null,
               null,
               special,
               special.iconItem
            );
            targetsById.put(target.id, target);
            allTargets.add(target);
         }

         Set<Block> slabs = new LinkedHashSet<>();

         for (Block block : Registries.BLOCK) {
            if (block instanceof SlabBlock) {
               slabs.add(block);
            }
         }

         if (!slabs.isEmpty()) {
            BaseFinderTarget slabTarget = new BaseFinderTarget(
               SLAB_GROUP_ID, SLAB_GROUP_DISPLAY_NAME, BaseFinderTarget.Kind.BLOCK, 2, null, null, null, Items.SMOOTH_STONE_SLAB, Set.copyOf(slabs)
            );
            targetsById.put(slabTarget.id, slabTarget);
            allTargets.add(slabTarget);
         }

         for (Block block : Registries.BLOCK) {
            if (block != Blocks.AIR
               && block != Blocks.CAVE_AIR
               && block != Blocks.VOID_AIR
               && block != Blocks.MOVING_PISTON) {
               Identifier registryId = Registries.BLOCK.getId(block);
               if (registryId != null) {
                  BaseFinderTarget target = new BaseFinderTarget(
                     "b:" + registryId,
                     translatedName(block.getTranslationKey()),
                     BaseFinderTarget.Kind.BLOCK,
                     scoresByRegistryId.getOrDefault(registryId.toString(), 1),
                     block,
                     null,
                     null,
                     blockIcon(block, registryId)
                  );
                  targetsById.put(target.id, target);
                  targetsByBlock.put(block, target);
                  allTargets.add(target);
               }
            }
         }

         for (EntityType<?> entityType : Registries.ENTITY_TYPE) {
            Identifier registryId = Registries.ENTITY_TYPE.getId(entityType);
            if (registryId != null) {
               SpawnEggItem spawnEgg = SpawnEggItem.forEntity(entityType);
               BaseFinderTarget target = new BaseFinderTarget(
                  "e:" + registryId,
                  translatedName(entityType.getTranslationKey()),
                  BaseFinderTarget.Kind.MOB,
                  scoresByRegistryId.getOrDefault(registryId.toString(), 1),
                  null,
                  entityType,
                  null,
                  spawnEgg == null ? Items.EGG : spawnEgg
               );
               targetsById.put(target.id, target);
               targetsByEntityType.put(entityType, target);
               allTargets.add(target);
            }
         }

         cachedTargetsById = targetsById;
         cachedTargetsByBlock = targetsByBlock;
         cachedTargetsByEntityType = targetsByEntityType;
         cachedAllTargets = allTargets;
      }
   }

   private static Item blockIcon(Block block, Identifier registryId) {
      Item blockItem = block.asItem();
      if (blockItem != Items.AIR) {
         return blockItem;
      }

      Item overrideItem = blockIconOverrides.get(registryId.getPath());
      if (overrideItem != null) {
         return overrideItem;
      }

      String itemPath = registryId.getPath();
      if (itemPath.startsWith(POTTED_BLOCK_PREFIX)) {
         return Items.FLOWER_POT;
      }

      if (itemPath.startsWith(ATTACHED_BLOCK_TEST_PREFIX)) {
         itemPath = itemPath.substring(ATTACHED_BLOCK_STRIP_PREFIX.length());
      }

      if (itemPath.contains(WALL_BLOCK_TEST_FRAGMENT)) {
         itemPath = itemPath.replace(WALL_BLOCK_REPLACE_FRAGMENT, WALL_BLOCK_REPLACEMENT);
      } else if (itemPath.equals(WALL_TORCH_PATH)) {
         itemPath = TORCH_ITEM_PATH;
      }

      Item resolvedItem = Registries.ITEM
         .getOptionalValue(Identifier.of(registryId.getNamespace(), itemPath))
         .orElse(Items.AIR);
      return resolvedItem == Items.AIR ? Items.BARRIER : resolvedItem;
   }

   public String displayName() {
      return this.displayName;
   }

   public int score() {
      return this.score;
   }

   public static BaseFinderTarget forSpecial(BaseFinderTarget.Special special) {
      return byId("s:" + special.name());
   }

   public Set<Block> blocks() {
      if (this.blockGroup != null) {
         return this.blockGroup;
      } else {
         return this.block == null ? Set.of() : Set.of(this.block);
      }
   }

   public BaseFinderTarget.Kind kind() {
      return this.kind;
   }

   public boolean isBlockEntityTarget() {
      return this.special == null && this.block instanceof BlockEntityProvider;
   }

   private BaseFinderTarget(
      String id,
      String displayName,
      BaseFinderTarget.Kind kind,
      int score,
      Block block,
      EntityType<?> entityType,
      BaseFinderTarget.Special special,
      Item iconItem
   ) {
      this(
         id,
         displayName,
         kind,
         score,
         block,
         entityType,
         special,
         iconItem,
         null
      );
   }

   public boolean requiresSectionScan() {
      return this.blockGroup != null || this.block != null && !(this.block instanceof BlockEntityProvider);
   }

   public static List<BaseFinderTarget> all() {
      initializeCatalog();
      return cachedAllTargets;
   }

   public static BaseFinderTarget byId(String id) {
      if (id == null) {
         return null;
      }

      initializeCatalog();
      return cachedTargetsById.get(id);
   }

   public ItemStack iconStack() {
      return new ItemStack(this.iconItem);
   }

   public enum Kind {
      SPECIAL("Особые"),
      BLOCK("Блоки"),
      MOB("Существа");

      private final String displayName;

      Kind(String displayName) {
         this.displayName = displayName;
      }

      public String displayName() {
         return this.displayName;
      }
   }

   public enum Special {
      CHARGED_CREEPER("Заряженный крипер", Items.CREEPER_HEAD, 11),
      ODD_BASALT("Базальтик", Items.BASALT, 9);

      private final String displayName;
      private final Item iconItem;
      private final int score;

      Special(String displayName, Item iconItem, int score) {
         this.displayName = displayName;
         this.iconItem = iconItem;
         this.score = score;
      }
   }
}
