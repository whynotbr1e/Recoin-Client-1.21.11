package ru.recoin.implement.features.modules.render;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.util.math.Box;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/** Chunk-owned snapshot, never held in a global map. Preserve the chunk's map order. */
public final class ChunkRenderIndex {
    public interface Source {
        ChunkRenderIndex recoin$blockIndex();
    }

    final List<BlockESP.Marked> marked = new ArrayList<>();
    final List<Chest> chests = new ArrayList<>();
    public final int size;

    record Chest(ChestBlockEntity entity, Box bounds) {}

    static ChunkRenderIndex of(WorldChunk chunk) {
        return ((Source) chunk).recoin$blockIndex();
    }

    public ChunkRenderIndex(WorldChunk chunk) {
        var entries = chunk.getBlockEntities();
        size = entries.size();
        for (BlockEntity entity : entries.values()) {
            int type = BlockESP.type(entity);
            if (type < 0) continue;
            Box bounds = new Box(entity.getPos());
            marked.add(new BlockESP.Marked(bounds, type));
            if (entity instanceof ChestBlockEntity chest) chests.add(new Chest(chest, bounds));
        }
    }
}
