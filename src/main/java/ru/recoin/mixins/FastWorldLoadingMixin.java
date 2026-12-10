package ru.recoin.mixins;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkSectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the player leave the "Downloading terrain" screen as soon as their standing chunk
 * is loaded in {@link ClientWorld}, instead of blocking on GPU mesh upload.
 */
@Mixin(targets = "net.minecraft.client.world.ClientChunkLoadProgress$LoadChunks")
public class FastWorldLoadingMixin {
    @Shadow @Final private ClientPlayerEntity player;
    @Shadow @Final private ClientWorld world;

    @Inject(method = "isReady", at = @At("HEAD"), cancellable = true)
    private void recoin$enterWorldWhenChunkLoaded(CallbackInfoReturnable<Boolean> cir) {
        if (world == null || player == null) return;
        int chunkX = ChunkSectionPos.getSectionCoord(player.getBlockX());
        int chunkZ = ChunkSectionPos.getSectionCoord(player.getBlockZ());
        if (world.getChunkManager().isChunkLoaded(chunkX, chunkZ)) {
            cir.setReturnValue(true);
        }
    }
}
