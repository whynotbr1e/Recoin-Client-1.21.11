package ru.recoin.common.util.world;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Unique;
import ru.recoin.api.event.EventHandler;
import ru.recoin.common.QuickImports;
import ru.recoin.core.Main;
import ru.recoin.implement.events.block.BlockEntityProgressEvent;
import ru.recoin.implement.events.block.BlockUpdateEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class BlockFinder implements QuickImports {
    Map<BlockPos, BlockEntity> entitiesByPosition = new java.util.LinkedHashMap<>();
    public java.util.Collection<BlockEntity> blockEntities = entitiesByPosition.values();
    public static BlockFinder INSTANCE = new BlockFinder();

    public BlockFinder() {
        Main.getInstance().getEventManager().register(this);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        entitiesByPosition.clear();
    }

    @EventHandler
    public void onBlockEntityProgress(BlockEntityProgressEvent e) {
        BlockEntity blockEntity = e.blockEntity();
        switch (e.type()) {
            case BlockEntityProgressEvent.Type.ADD -> {
                entitiesByPosition.putIfAbsent(blockEntity.getPos().toImmutable(), blockEntity);
            }
            case BlockEntityProgressEvent.Type.REMOVE -> entitiesByPosition.remove(blockEntity.getPos(), blockEntity);
        }
    }
}
