package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.chunk.WorldChunk;

/** Keep loaded chunks separate across the foreground and parked accounts. */
public final class Class_3a810343 {
   private static final Map<ClientWorld, Set<WorldChunk>> chunks = new WeakHashMap<>();
   private static int revision;

   public static void 方徸() {
      ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
         chunks.computeIfAbsent(world, key -> Collections.newSetFromMap(new WeakHashMap<>())).add(chunk);
         revision++;
      });
      ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> {
         var loaded = chunks.get(world);
         if (loaded != null && loaded.remove(chunk)) revision++;
      });
   }

   public static int 方徺() { return revision; }

   public static List<WorldChunk> loadedChunks(ClientWorld world) {
      var loaded = chunks.get(world);
      return loaded == null ? List.of() : List.copyOf(loaded);
   }

   public static List<BlockEntity> 方德(ClientWorld world) {
      var loaded = chunks.get(world);
      if (loaded == null) return List.of();
      List<BlockEntity> entities = new ArrayList<>();
      for (WorldChunk chunk : loaded) entities.addAll(chunk.getBlockEntities().values());
      return entities;
   }
}
