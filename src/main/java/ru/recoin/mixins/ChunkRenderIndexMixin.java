package ru.recoin.mixins;

import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.render.ChunkRenderIndex;

@Mixin(WorldChunk.class)
abstract class ChunkRenderIndexMixin implements ChunkRenderIndex.Source {
    @Unique private ChunkRenderIndex recoin$blocks;

    @Override
    public ChunkRenderIndex recoin$blockIndex() {
        WorldChunk chunk = (WorldChunk) (Object) this;
        // A lazy getBlockEntity can also purge a removed entry without removeBlockEntity.
        if (recoin$blocks == null || recoin$blocks.size != chunk.getBlockEntities().size()) {
            recoin$blocks = new ChunkRenderIndex(chunk);
        }
        return recoin$blocks;
    }

    @Inject(method = {"setBlockEntity", "removeBlockEntity", "clear", "loadFromPacket"}, at = @At("RETURN"))
    private void recoin$invalidateBlocks(CallbackInfo ci) {
        recoin$blocks = null;
    }
}
