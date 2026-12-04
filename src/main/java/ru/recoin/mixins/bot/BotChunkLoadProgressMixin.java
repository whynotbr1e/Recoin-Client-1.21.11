package ru.recoin.mixins.bot;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkSectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(targets = "net.minecraft.client.world.ClientChunkLoadProgress$LoadChunks")
public class BotChunkLoadProgressMixin {
    @Shadow
    @Final
    private ClientPlayerEntity player;
    @Shadow
    @Final
    private ClientWorld world;

    @Inject(method = "isReady", at = @At("HEAD"), cancellable = true)
    private void recoin$botReady(CallbackInfoReturnable<Boolean> cir) {
        if (!BotSessions.isBackground()) return;
        cir.setReturnValue(world.getChunkManager().isChunkLoaded(
                ChunkSectionPos.getSectionCoord(player.getBlockX()), ChunkSectionPos.getSectionCoord(player.getBlockZ())));
    }
}
