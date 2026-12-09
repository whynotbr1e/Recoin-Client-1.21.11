package ru.recoin.common.util.mining;

import net.minecraft.client.MinecraftClient;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.util.math.BlockPos;

public final class BaseFinderBaseStore {
   private static final double Й西 = 48.0;
   private static final long йя = 4000L;
   private static final List<BaseFinderBaseStore.Base> bases = new ArrayList<>();
   private static boolean loaded;
   private static boolean dirty;
   private static long lastSaveMillis;
   private static final double INITIAL_NEAREST_DISTANCE = Double.MAX_VALUE;
   private static final double BASE_CLUSTER_RADIUS = 48.0;
   private static final String STORE_FILE = "basefinder_bases.json";
   private static final long SAVE_INTERVAL_MILLIS = 4000L;
   private static final String WRITE_DIMENSION_KEY = "dim";
   private static final String WRITE_ANARCHY_KEY = "anarchy";
   private static final String WRITE_FINDER_KEY = "finder";
   private static final String WRITE_FOUND_KEY = "found";
   private static final String WRITE_UPDATED_KEY = "upd";
   private static final String WRITE_SUM_X_KEY = "sx";
   private static final String WRITE_SUM_Y_KEY = "sy";
   private static final String WRITE_SUM_Z_KEY = "sz";
   private static final String WRITE_COUNT_KEY = "n";
   private static final String WRITE_SCORE_KEY = "score";
   private static final String WRITE_BLOCK_COUNTS_KEY = "counts";
   private static final String WRITE_BASES_KEY = "bases";
   private static final String READ_BASES_KEY = "bases";
   private static final String READ_DIMENSION_KEY = "dim";
   private static final String READ_ANARCHY_KEY = "anarchy";
   private static final String READ_FINDER_KEY = "finder";
   private static final String CHECK_FOUND_KEY = "found";
   private static final String READ_FOUND_KEY = "found";
   private static final String CHECK_UPDATED_KEY = "upd";
   private static final String READ_UPDATED_KEY = "upd";
   private static final String CHECK_SUM_X_KEY = "sx";
   private static final String READ_SUM_X_KEY = "sx";
   private static final String CHECK_SUM_Y_KEY = "sy";
   private static final String READ_SUM_Y_KEY = "sy";
   private static final String CHECK_SUM_Z_KEY = "sz";
   private static final String READ_SUM_Z_KEY = "sz";
   private static final String CHECK_COUNT_KEY = "n";
   private static final String READ_COUNT_KEY = "n";
   private static final String CHECK_SCORE_KEY = "score";
   private static final String READ_SCORE_KEY = "score";
   private static final String CHECK_BLOCK_COUNTS_KEY = "counts";
   private static final String READ_BLOCK_COUNTS_OBJECT_KEY = "counts";
   private static final String READ_BLOCK_COUNTS_ENTRIES_KEY = "counts";

   public static synchronized Map<String, List<BaseFinderBaseStore.Base>> groupByAnarchy(List<BaseFinderBaseStore.Base> bases) {
      Map<String, List<BaseFinderBaseStore.Base>> groups = new LinkedHashMap<>();
      List<String> anarchies = new ArrayList<>();

      for (BaseFinderBaseStore.Base base : bases) {
         String anarchy = base.anarchy != null && !base.anarchy.isEmpty()
            ? base.anarchy
            : "";
         if (groups.computeIfAbsent(anarchy, missingAnarchyKey -> new ArrayList<>()).isEmpty()) {
            anarchies.add(anarchy);
         }

         groups.get(anarchy).add(base);
      }

      anarchies.sort(
         (leftAnarchy, rightAnarchy) -> {
            int sizeDifference = groups.get(rightAnarchy).size()
               - groups.get(leftAnarchy).size();
            return sizeDifference != 0 ? sizeDifference : leftAnarchy.compareTo(rightAnarchy);
         }
      );
      Map<String, List<BaseFinderBaseStore.Base>> sortedGroups = new LinkedHashMap<>();

      for (String anarchy : anarchies) {
         sortedGroups.put(anarchy, groups.get(anarchy));
      }

      return sortedGroups;
   }

   private static File storeFile() {
      return new File(new File(MinecraftClient.getInstance().runDirectory, "recoin/mining"), STORE_FILE);
   }

   private static void save() {
      lastSaveMillis = System.currentTimeMillis();
      dirty = false;

      try {
         JsonArray array = new JsonArray();

         for (BaseFinderBaseStore.Base base : bases) {
            JsonObject object = new JsonObject();
            object.addProperty(WRITE_DIMENSION_KEY, base.dimension);
            object.addProperty(WRITE_ANARCHY_KEY, base.anarchy);
            object.addProperty(WRITE_FINDER_KEY, base.finder);
            object.addProperty(WRITE_FOUND_KEY, base.foundAtMillis);
            object.addProperty(WRITE_UPDATED_KEY, base.updatedAtMillis);
            object.addProperty(WRITE_SUM_X_KEY, base.sumX);
            object.addProperty(WRITE_SUM_Y_KEY, base.sumY);
            object.addProperty(WRITE_SUM_Z_KEY, base.sumZ);
            object.addProperty(WRITE_COUNT_KEY, base.blockCount);
            object.addProperty(WRITE_SCORE_KEY, base.score);
            JsonObject counts = new JsonObject();
            base.blockCounts
               .forEach(
                  (blockType, count) -> counts.addProperty(blockType.id(), count)
               );
            object.add(WRITE_BLOCK_COUNTS_KEY, counts);
            array.add(object);
         }

         JsonObject root = new JsonObject();
         root.add(WRITE_BASES_KEY, array);
         File file = storeFile();
         if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
         }

         Files.writeString(file.toPath(), root.toString(), StandardCharsets.UTF_8);
      } catch (Throwable ignoredSaveFailure) {
      }
   }

   public static synchronized void saveIfDue() {
      if (dirty) {
         long now = System.currentTimeMillis();
         if (now - lastSaveMillis >= SAVE_INTERVAL_MILLIS) {
            save();
         }
      }
   }

   public static synchronized void flush() {
      if (dirty) save();
   }

   private BaseFinderBaseStore() {
   }

   public static synchronized void clear() {
      loadIfNeeded();
      bases.clear();
      dirty = true;
      save();
   }

   public static synchronized BaseFinderBaseStore.Base recordBlock(
      BaseFinderTarget blockType,
      BlockPos position,
      String dimension,
      String anarchy,
      String finder
   ) {
      loadIfNeeded();
      BaseFinderBaseStore.Base nearest = null;
      double nearestDistance = INITIAL_NEAREST_DISTANCE;

      for (BaseFinderBaseStore.Base base : bases) {
         if (base.dimension.equals(dimension) && base.anarchy.equals(anarchy)) {
            BlockPos center = base.center();
            double deltaX = center.getX() - position.getX();
            double deltaZ = center.getZ() - position.getZ();
            double distance = Math.sqrt(
               deltaX * deltaX + deltaZ * deltaZ
            );
            if (distance < BASE_CLUSTER_RADIUS && distance < nearestDistance) {
               nearestDistance = distance;
               nearest = base;
            }
         }
      }

      if (nearest == null) {
         nearest = new BaseFinderBaseStore.Base(dimension, anarchy, finder);
         bases.add(nearest);
      }

      nearest.recordBlock(blockType, position);
      dirty = true;
      return nearest;
   }

   public static synchronized boolean remove(BaseFinderBaseStore.Base base) {
      loadIfNeeded();
      boolean removed = bases.remove(base);
      if (removed) {
         dirty = true;
         save();
      }

      return removed;
   }

   private static void loadIfNeeded() {
      if (!loaded) {
         loaded = true;

         try {
            File file = storeFile();
            if (!file.isFile()) {
               return;
            }

            JsonElement root = JsonParser.parseString(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            if (!root.isJsonObject()) {
               return;
            }

            JsonElement array = root.getAsJsonObject().get(READ_BASES_KEY);
            if (array == null || !array.isJsonArray()) {
               return;
            }

            for (JsonElement element : array.getAsJsonArray()) {
               if (element.isJsonObject()) {
                  JsonObject object = element.getAsJsonObject();
                  BaseFinderBaseStore.Base base = new BaseFinderBaseStore.Base(
                     stringOrEmpty(object, READ_DIMENSION_KEY), stringOrEmpty(object, READ_ANARCHY_KEY), stringOrEmpty(object, READ_FINDER_KEY)
                  );
                  base.foundAtMillis = object.has(CHECK_FOUND_KEY)
                     ? object.get(READ_FOUND_KEY).getAsLong()
                     : System.currentTimeMillis();
                  base.updatedAtMillis = object.has(CHECK_UPDATED_KEY)
                     ? object.get(READ_UPDATED_KEY).getAsLong()
                     : base.foundAtMillis;
                  base.sumX = object.has(CHECK_SUM_X_KEY) ? object.get(READ_SUM_X_KEY).getAsDouble() : 0.0;
                  base.sumY = object.has(CHECK_SUM_Y_KEY) ? object.get(READ_SUM_Y_KEY).getAsDouble() : 0.0;
                  base.sumZ = object.has(CHECK_SUM_Z_KEY) ? object.get(READ_SUM_Z_KEY).getAsDouble() : 0.0;
                  base.blockCount = object.has(CHECK_COUNT_KEY) ? object.get(READ_COUNT_KEY).getAsInt() : 0;
                  base.score = object.has(CHECK_SCORE_KEY) ? object.get(READ_SCORE_KEY).getAsInt() : 0;
                  if (object.has(CHECK_BLOCK_COUNTS_KEY) && object.get(READ_BLOCK_COUNTS_OBJECT_KEY).isJsonObject()) {
                     for (Entry<String, JsonElement> entry : object.getAsJsonObject(READ_BLOCK_COUNTS_ENTRIES_KEY).entrySet()) {
                        BaseFinderTarget blockType = BaseFinderTarget.byId(entry.getKey());
                        if (blockType == null) {
                           blockType = BaseFinderTarget.byId(BaseFinderTarget.resolveLegacyId(entry.getKey()));
                        }

                        if (blockType != null) {
                           try {
                              base.blockCounts.put(blockType, entry.getValue().getAsInt());
                           } catch (Exception ignoredCountFailure) {
                           }
                        }
                     }
                  }

                  if (base.blockCount > 0) {
                     bases.add(base);
                  }
               }
            }
         } catch (Throwable ignoredLoadFailure) {
         }
      }
   }

   public static synchronized int size() {
      loadIfNeeded();
      return bases.size();
   }

   private static String stringOrEmpty(JsonObject object, String key) {
      return object.has(key) && !object.get(key).isJsonNull()
         ? object.get(key).getAsString()
         : "";
   }

   public static synchronized List<BaseFinderBaseStore.Base> listByScore() {
      loadIfNeeded();
      List<BaseFinderBaseStore.Base> result = new ArrayList<>(bases);
      result.sort(Comparator.comparingInt(BaseFinderBaseStore.Base::score).reversed());
      return result;
   }

   public static final class Base {
      private final Map<BaseFinderTarget, Integer> blockCounts = new LinkedHashMap<>();
      private double sumX;
      private double sumY;
      private double sumZ;
      private int blockCount;
      private int score;
      private long foundAtMillis;
      private long updatedAtMillis;
      private final String dimension;
      private final String anarchy;
      private final String finder;
      private transient Set<Long> packedPositions;
      private static final double BLOCK_CENTER_X = 0.5;
      private static final double BLOCK_CENTER_Y = 0.5;
      private static final double BLOCK_CENTER_Z = 0.5;

      public int blockCount() {
         return this.blockCount;
      }

      public List<Entry<BaseFinderTarget, Integer>> topBlockCounts(int limit) {
         List<Entry<BaseFinderTarget, Integer>> entries = new ArrayList<>(this.blockCounts.entrySet());
         entries.sort(
            Comparator.<Entry<BaseFinderTarget, Integer>>comparingInt(
                  entry -> entry.getKey().score() * entry.getValue()
               )
               .reversed()
         );
         return entries.size() <= limit
            ? entries
            : entries.subList(0, limit);
      }

      public long updatedAtMillis() {
         return this.updatedAtMillis;
      }

      public String dimension() {
         return this.dimension;
      }

      public BlockPos center() {
         return this.blockCount == 0 ? BlockPos.ORIGIN : BlockPos.ofFloored(this.sumX / this.blockCount, this.sumY / this.blockCount, this.sumZ / this.blockCount);
      }

      public long foundAtMillis() {
         return this.foundAtMillis;
      }

      private Base(String dimension, String anarchy, String finder) {
         this.dimension = dimension;
         this.anarchy = anarchy;
         this.finder = finder;
         this.foundAtMillis = System.currentTimeMillis();
         this.updatedAtMillis = this.foundAtMillis;
      }

      private void recordBlock(BaseFinderTarget blockType, BlockPos position) {
         if (this.packedPositions == null) {
            this.packedPositions = new HashSet<>();
         }

         if (this.packedPositions.add(position.asLong())) {
            this.blockCounts.merge(blockType, 1, Integer::sum);
            this.sumX = this.sumX + position.getX();
            this.sumY = this.sumY + position.getY();
            this.sumZ = this.sumZ + position.getZ();
            this.blockCount++;
            this.score = this.score + blockType.score();
            this.updatedAtMillis = System.currentTimeMillis();
         }
      }

      public String finder() {
         return this.finder;
      }

      public Map<BaseFinderTarget, Integer> blockCounts() {
         return this.blockCounts;
      }

      public int score() {
         return this.score;
      }

      public String anarchy() {
         return this.anarchy;
      }

      public int collectNearbyBlocks(
         double x,
         double y,
         double z,
         double radiusSquared,
         List<BlockPos> output
      ) {
         synchronized (BaseFinderBaseStore.class) {
            if (this.packedPositions != null && !this.packedPositions.isEmpty()) {
               int collected = 0;

               for (long packedPosition : this.packedPositions) {
                  int blockX = BlockPos.unpackLongX(packedPosition);
                  int blockY = BlockPos.unpackLongY(packedPosition);
                  int blockZ = BlockPos.unpackLongZ(packedPosition);
                  double deltaX = blockX + BLOCK_CENTER_X - x;
                  double deltaY = blockY + BLOCK_CENTER_Y - y;
                  double deltaZ = blockZ + BLOCK_CENTER_Z - z;
                  if (!(
                     deltaX * deltaX
                           + deltaY * deltaY
                           + deltaZ * deltaZ
                        > radiusSquared
                  )) {
                     output.add(new BlockPos(blockX, blockY, blockZ));
                     collected++;
                  }
               }

               return collected;
            } else {
               return 0;
            }
         }
      }
   }
}
