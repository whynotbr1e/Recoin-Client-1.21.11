package ru.recoin.common.util.mining;

import net.minecraft.client.MinecraftClient;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;

public final class BaseFinderChunkStore {
   private static final long SAVE_INTERVAL_MS = 15000L;
   private static final Map<String, Set<Long>> chunksByServer = new HashMap<>();
   private static boolean loaded;
   private static boolean dirty;
   private static long lastSaveMillis;
   private static final long SAVE_THROTTLE_MS = 15000L;
   private static final String FILE_NAME = "basefinder_chunks.json";

   public static synchronized void markVisited(String serverKey, long chunkPos) {
      load();
      if (chunksByServer.computeIfAbsent(normalizeServerKey(serverKey), normalizedServerKey -> new HashSet<>()).add(chunkPos)) {
         dirty = true;
      }
   }

   public static synchronized boolean isVisited(String serverKey, long chunkPos) {
      load();
      Set<Long> visitedChunks = chunksByServer.get(normalizeServerKey(serverKey));
      return visitedChunks != null && visitedChunks.contains(chunkPos);
   }

   private static String normalizeServerKey(String serverKey) {
      return serverKey == null ? "" : serverKey;
   }

   public static synchronized void saveIfDue() {
      if (dirty) {
         long nowMillis = System.currentTimeMillis();
         if (nowMillis - lastSaveMillis >= SAVE_THROTTLE_MS) {
            save();
         }
      }
   }

   public static synchronized void flush() {
      if (dirty) save();
   }

   private BaseFinderChunkStore() {
   }

   public static synchronized int visitedCount(String serverKey) {
      load();
      Set<Long> visitedChunks = chunksByServer.get(normalizeServerKey(serverKey));
      return visitedChunks == null ? 0 : visitedChunks.size();
   }

   private static void save() {
      lastSaveMillis = System.currentTimeMillis();
      dirty = false;

      try {
         JsonObject root = new JsonObject();
         chunksByServer.forEach((serverKey, chunks) -> {
            JsonArray chunkArray = new JsonArray();
            chunks.forEach(chunkArray::add);
            root.add(serverKey, chunkArray);
         });
         File file = file();
         if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
         }

         Files.writeString(file.toPath(), root.toString(), StandardCharsets.UTF_8);
      } catch (Throwable var2) {
      }
   }

   private static void load() {
      if (!loaded) {
         loaded = true;

         try {
            File file = file();
            if (!file.isFile()) {
               return;
            }

            JsonElement root = JsonParser.parseString(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            if (!root.isJsonObject()) {
               return;
            }

            for (Entry<String, JsonElement> serverEntry : root.getAsJsonObject().entrySet()) {
               if (serverEntry.getValue().isJsonArray()) {
                  Set<Long> chunks = new HashSet<>();

                  for (JsonElement chunk : serverEntry.getValue().getAsJsonArray()) {
                     try {
                        chunks.add(chunk.getAsLong());
                     } catch (Exception var8) {
                     }
                  }

                  if (!chunks.isEmpty()) {
                     chunksByServer.put(serverEntry.getKey(), chunks);
                  }
               }
            }
         } catch (Throwable var9) {
         }
      }
   }

   public static synchronized void removeServer(String serverKey) {
      load();
      if (chunksByServer.remove(normalizeServerKey(serverKey)) != null) {
         dirty = true;
         save();
      }
   }

   private static File file() {
      return new File(new File(MinecraftClient.getInstance().runDirectory, "recoin/mining"), FILE_NAME);
   }

   public static synchronized void clear() {
      load();
      chunksByServer.clear();
      dirty = true;
      save();
   }
}
