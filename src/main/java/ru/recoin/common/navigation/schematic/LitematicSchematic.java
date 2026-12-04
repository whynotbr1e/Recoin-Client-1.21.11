package ru.recoin.common.navigation.schematic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.stream.Stream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.registry.Registries;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.block.Blocks;
import net.minecraft.util.BlockRotation;
import net.minecraft.block.BlockState;

public final class LitematicSchematic {
   private final String name;
   private final Map<BlockPos, BlockState> blocks;
   private final BlockPos min;
   private final BlockPos max;

   private LitematicSchematic(String name, Map<BlockPos, BlockState> blocks) {
      this.name = name;
      this.blocks = blocks;
      int minX = Integer.MAX_VALUE;
      int minY = Integer.MAX_VALUE;
      int minZ = Integer.MAX_VALUE;
      int maxX = Integer.MIN_VALUE;
      int maxY = Integer.MIN_VALUE;
      int maxZ = Integer.MIN_VALUE;

      for (BlockPos p : blocks.keySet()) {
         minX = Math.min(minX, p.getX());
         minY = Math.min(minY, p.getY());
         minZ = Math.min(minZ, p.getZ());
         maxX = Math.max(maxX, p.getX());
         maxY = Math.max(maxY, p.getY());
         maxZ = Math.max(maxZ, p.getZ());
      }

      this.min = blocks.isEmpty() ? BlockPos.ORIGIN : new BlockPos(minX, minY, minZ);
      this.max = blocks.isEmpty() ? BlockPos.ORIGIN : new BlockPos(maxX, maxY, maxZ);
   }

   public static Path folder() {
      Path dir = MinecraftClient.getInstance().runDirectory.toPath().resolve("recoin").resolve("schematics");

      try {
         Files.createDirectories(dir);
      } catch (IOException var2) {
      }

      return dir;
   }

   public static List<String> listFiles() {
      List<String> out = new ArrayList<>();

      try (Stream<Path> stream = Files.list(folder())) {
         stream.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".litematic"))
            .map(p -> p.getFileName().toString())
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .forEach(out::add);
      } catch (IOException var6) {
      }

      return out;
   }

   public static LitematicSchematic load(String fileName) throws IOException {
      NbtCompound root = NbtIo.readCompressed(folder().resolve(fileName), NbtSizeTracker.ofUnlimitedBytes());
      NbtCompound regions = root.getCompoundOrEmpty("Regions");
      Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();

      for (String key : regions.getKeys()) {
         readRegion(regions.getCompoundOrEmpty(key), blocks);
      }

      if (blocks.isEmpty()) {
         throw new IOException("пустая схематика");
      } else {
         return new LitematicSchematic(fileName, normalize(blocks));
      }
   }

   private static void readRegion(NbtCompound region, Map<BlockPos, BlockState> out) {
      NbtCompound pos = region.getCompoundOrEmpty("Position");
      NbtCompound size = region.getCompoundOrEmpty("Size");
      int sx = size.getInt("x", 0);
      int sy = size.getInt("y", 0);
      int sz = size.getInt("z", 0);
      int ox = pos.getInt("x", 0) + (sx < 0 ? sx + 1 : 0);
      int oy = pos.getInt("y", 0) + (sy < 0 ? sy + 1 : 0);
      int oz = pos.getInt("z", 0) + (sz < 0 ? sz + 1 : 0);
      sx = Math.abs(sx);
      sy = Math.abs(sy);
      sz = Math.abs(sz);
      NbtList paletteTag = region.getListOrEmpty("BlockStatePalette");
      BlockState[] palette = new BlockState[paletteTag.size()];

      for (int i = 0; i < palette.length; i++) {
         palette[i] = NbtHelper.toBlockState(Registries.BLOCK, paletteTag.getCompoundOrEmpty(i));
      }

      long[] data = region.getLongArray("BlockStates").orElse(new long[0]);
      if (palette.length != 0 && data.length != 0) {
         int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(palette.length - 1));
         long mask = (1L << bits) - 1L;
         long volume = (long)sx * sy * sz;

         for (long index = 0L; index < volume; index++) {
            long bit = index * bits;
            int start = (int)(bit >> 6);
            int end = (int)(bit + bits - 1L >> 6);
            int offset = (int)(bit & 63L);
            if (end >= data.length) {
               break;
            }

            long value = start == end ? data[start] >>> offset & mask : (data[start] >>> offset | data[end] << 64 - offset) & mask;
            if (value < palette.length) {
               BlockState state = palette[(int)value];
               if (!state.isAir()) {
                  int x = (int)(index % sx);
                  int z = (int)(index / sx % sz);
                  int y = (int)(index / ((long)sx * sz));
                  out.put(new BlockPos(ox + x, oy + y, oz + z), state);
               }
            }
         }
      }
   }

   private static Map<BlockPos, BlockState> normalize(Map<BlockPos, BlockState> blocks) {
      int minX = Integer.MAX_VALUE;
      int minY = Integer.MAX_VALUE;
      int minZ = Integer.MAX_VALUE;

      for (BlockPos p : blocks.keySet()) {
         minX = Math.min(minX, p.getX());
         minY = Math.min(minY, p.getY());
         minZ = Math.min(minZ, p.getZ());
      }

      Map<BlockPos, BlockState> out = new LinkedHashMap<>();

      for (Entry<BlockPos, BlockState> e : blocks.entrySet()) {
         out.put(e.getKey().add(-minX, -minY, -minZ), e.getValue());
      }

      return out;
   }

   public Map<BlockPos, BlockState> place(BlockPos origin, BlockRotation rotation) {
      Map<BlockPos, BlockState> out = new LinkedHashMap<>();

      for (Entry<BlockPos, BlockState> e : this.blocks.entrySet()) {
         BlockPos rel = e.getKey().rotate(rotation);
         BlockState state = e.getValue().rotate(rotation);
         if (!state.isOf(Blocks.STRUCTURE_VOID)) {
            out.put(origin.add(rel), state);
         }
      }

      return out;
   }

   public String getName() {
      return this.name;
   }

   public int size() {
      return this.blocks.size();
   }

   public BlockPos getMin() {
      return this.min;
   }

   public BlockPos getMax() {
      return this.max;
   }
}
