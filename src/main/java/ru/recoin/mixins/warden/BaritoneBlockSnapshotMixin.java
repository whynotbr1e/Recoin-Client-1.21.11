package ru.recoin.mixins.warden;

import baritone.utils.accessor.IChunkArray;
import baritone.utils.accessor.IClientChunkProvider;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "baritone.utils.BlockStateInterface", remap = false)
public abstract class BaritoneBlockSnapshotMixin {
    @Shadow @Final protected World world;

    // This private snapshot only serves getChunk/isChunkLoaded. Building the
    // renderer's active-section set for it every tick is unnecessary.
    @Redirect(method = "<init>(Lbaritone/api/utils/IPlayerContext;Z)V", require = 1, at = @At(value = "INVOKE",
            target = "Lbaritone/utils/accessor/IClientChunkProvider;createThreadSafeCopy()Lnet/minecraft/client/world/ClientChunkManager;"))
    private ClientChunkManager recoin$blockSnapshot(IClientChunkProvider source) {
        if (!(world instanceof ClientWorld clientWorld)) return source.createThreadSafeCopy();
        IChunkArray original = source.extractReferenceArray();
        ClientChunkManager copy = new ClientChunkManager(clientWorld, original.viewDistance() - 3);
        IChunkArray target = ((IClientChunkProvider) (Object) copy).extractReferenceArray();
        if (!(target instanceof ChunkSnapshotAccessor map) || target.viewDistance() != original.viewDistance()) {
            return source.createThreadSafeCopy();
        }
        copy.setChunkMapCenter(original.centerX(), original.centerZ());
        var from = original.getChunks();
        var to = target.getChunks();
        if (from == to) throw new IllegalStateException("Chunk snapshot aliases live world");
        int count = 0;
        for (int i = 0; i < from.length(); i++) {
            var chunk = from.get(i);
            if (chunk == null) continue;
            var pos = chunk.getPos();
            if (!map.recoin$inRadius(pos.x, pos.z)) continue;
            int index = map.recoin$index(pos.x, pos.z);
            if (to.get(index) != null) return source.createThreadSafeCopy();
            to.set(index, chunk);
            count++;
        }
        map.recoin$setCount(count);
        return copy;
    }
}
