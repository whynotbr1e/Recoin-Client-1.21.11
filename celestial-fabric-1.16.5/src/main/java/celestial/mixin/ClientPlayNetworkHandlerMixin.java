package celestial.mixin;

import celestial.CelestialClient;
import celestial.modules.render.StructureTimer;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onBlockUpdate", at = @At("TAIL"))
    private void celestial$blockUpdate(BlockUpdateS2CPacket packet, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        StructureTimer mod = CelestialClient.INSTANCE.moduleManager.get(StructureTimer.class);
        if (mod != null) mod.observe(packet.getPos(), packet.getState());
    }

    @Inject(method = "onChunkDeltaUpdate", at = @At("TAIL"))
    private void celestial$chunkUpdate(ChunkDeltaUpdateS2CPacket packet, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        StructureTimer mod = CelestialClient.INSTANCE.moduleManager.get(StructureTimer.class);
        if (mod != null) packet.visitUpdates(mod::observe);
    }
}
