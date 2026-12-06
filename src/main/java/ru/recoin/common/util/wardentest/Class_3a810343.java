package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.Unload;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.world.chunk.WorldChunk;

public final class Class_3a810343 {
   public static Set<WorldChunk> 字摬 = new LinkedHashSet<>();
   public static ClientWorld 字摭;
   public static int 字摮;

   public static void 方徸() {
      ClientChunkEvents.CHUNK_LOAD.register(Class_3a810343::方徹);
      ClientChunkEvents.CHUNK_UNLOAD.register((Unload)(var0, var1) -> {
         if (字摬.remove(var1)) {
            字摮++;
         }
      });
   }

   public static int 方徺() {
      return 字摮;
   }

   public static List<BlockEntity> 方德(ClientWorld var0) {
      if (var0 != 字摭) {
         return List.of();
      }

      ArrayList var1 = new ArrayList();

      for (WorldChunk var3 : 字摬) {
         var1.addAll(var3.getBlockEntities().values());
      }

      return var1;
   }

   public static void 方徹(ClientWorld var0, WorldChunk var1) {
      if (字摭 != var0) {
         字摬.clear();
         字摭 = var0;
      }

      字摬.add(var1);
      字摮++;
   }
}
