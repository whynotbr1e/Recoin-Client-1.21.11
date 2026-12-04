package ru.recoin.common.navigation.tasks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class NukerTargets {
   private static final Set<Block> TARGET_BLOCKS = ConcurrentHashMap.newKeySet();
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static boolean loaded;

   private NukerTargets() {
   }

   private static Path file() {
      return MinecraftClient.getInstance().runDirectory.toPath().resolve("recoin").resolve("nuker_blocks.json");
   }

   private static void ensureLoaded() {
      if (!loaded) {
         loaded = true;
         load();
         if (TARGET_BLOCKS.isEmpty()) {
            TARGET_BLOCKS.add(Blocks.FIRE);
            TARGET_BLOCKS.add(Blocks.SOUL_FIRE);
            save();
         }
      }
   }

   public static boolean addBlock(Block block) {
      ensureLoaded();
      if (block != null && block != Blocks.AIR && block != Blocks.CAVE_AIR && block != Blocks.VOID_AIR) {
         boolean added = TARGET_BLOCKS.add(block);
         if (block == Blocks.FIRE) {
            TARGET_BLOCKS.add(Blocks.SOUL_FIRE);
         }

         if (added) {
            save();
         }

         return added;
      } else {
         return false;
      }
   }

   public static boolean removeBlock(Block block) {
      ensureLoaded();
      if (block == null) {
         return false;
      }

      boolean removed = TARGET_BLOCKS.remove(block);
      if (block == Blocks.FIRE) {
         TARGET_BLOCKS.remove(Blocks.SOUL_FIRE);
      }

      if (removed) {
         save();
      }

      return removed;
   }

   public static void clearBlocks() {
      ensureLoaded();
      TARGET_BLOCKS.clear();
      save();
   }

   public static boolean containsBlock(Block block) {
      ensureLoaded();
      return block != null && TARGET_BLOCKS.contains(block);
   }

   public static Set<Block> getTargetBlocks() {
      ensureLoaded();
      return Collections.unmodifiableSet(TARGET_BLOCKS);
   }

   public static List<String> getAddedBlockNames() {
      ensureLoaded();
      List<String> list = new ArrayList<>();

      for (Block b : TARGET_BLOCKS) {
         Identifier id = Registries.BLOCK.getId(b);
         list.add(id.getPath());
      }

      Collections.sort(list);
      return list;
   }

   public static List<String> getAvailableBlockNames() {
      List<String> list = new ArrayList<>();

      for (Block b : Registries.BLOCK) {
         if (b != Blocks.AIR && b != Blocks.CAVE_AIR && b != Blocks.VOID_AIR) {
            list.add(Registries.BLOCK.getId(b).getPath());
         }
      }

      Collections.sort(list);
      return list;
   }

   public static Block findBlock(String name) {
      if (name == null || name.trim().isEmpty()) {
         return null;
      }

      String clean = name.trim().toLowerCase(Locale.ROOT);
      if (clean.contains(":")) {
         Block block = byId(Identifier.tryParse(clean));
         if (block != null) {
            return block;
         }
      }

      Block direct = byId(Identifier.tryParse("minecraft:" + clean));
      if (direct != null) {
         return direct;
      }

      String normalizedClean = clean.replace(" ", "_").replace("-", "_");
      Block normalized = byId(Identifier.tryParse("minecraft:" + normalizedClean));
      if (normalized != null) {
         return normalized;
      }

      for (Block b : Registries.BLOCK) {
         if (b != Blocks.AIR && b != Blocks.CAVE_AIR && b != Blocks.VOID_AIR && Registries.BLOCK.getId(b).getPath().equalsIgnoreCase(normalizedClean)) {
            return b;
         }
      }

      for (Block b : Registries.BLOCK) {
         if (b != Blocks.AIR && b != Blocks.CAVE_AIR && b != Blocks.VOID_AIR) {
            String translated = b.getName().getString().toLowerCase(Locale.ROOT);
            if (translated.equalsIgnoreCase(clean) || translated.equalsIgnoreCase(normalizedClean)) {
               return b;
            }
         }
      }

      return null;
   }

   private static Block byId(Identifier id) {
      if (id == null) {
         return null;
      }

      Optional<Block> optional = Registries.BLOCK.getOptionalValue(id);
      return optional.isPresent() && optional.get() != Blocks.AIR ? optional.get() : null;
   }

   private static void load() {
      try {
         Path file = file();
         if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
               Type type = new TypeToken<List<String>>() {}.getType();
               List<String> list = GSON.fromJson(reader, type);
               if (list != null) {
                  TARGET_BLOCKS.clear();

                  for (String idStr : list) {
                     if (idStr != null && !idStr.trim().isEmpty()) {
                        Block block = byId(Identifier.tryParse(idStr.contains(":") ? idStr : "minecraft:" + idStr));
                        if (block != null && block != Blocks.CAVE_AIR && block != Blocks.VOID_AIR) {
                           TARGET_BLOCKS.add(block);
                        }
                     }
                  }
               }
            }
         }
      } catch (Exception ignored) {
      }
   }

   private static void save() {
      try {
         Path file = file();
         Files.createDirectories(file.getParent());
         List<String> list = new ArrayList<>();

         for (Block b : TARGET_BLOCKS) {
            list.add(Registries.BLOCK.getId(b).toString());
         }

         try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(list, writer);
         }
      } catch (Exception ignored) {
      }
   }
}
