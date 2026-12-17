package ru.recoin.mixins.warden;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.client.world.ClientChunkManager$ClientChunkMap")
public interface ChunkSnapshotAccessor {
    @Invoker("isInRadius")
    boolean recoin$inRadius(int x, int z);

    @Invoker("getIndex")
    int recoin$index(int x, int z);

    @Accessor("loadedChunkCount")
    void recoin$setCount(int count);
}
