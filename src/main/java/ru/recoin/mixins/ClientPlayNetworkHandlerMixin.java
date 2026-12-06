package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.UnloadChunkS2CPacket;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.chunk.WorldChunk;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.block.BlockUpdateEvent;
import ru.recoin.implement.events.chat.ChatEvent;
import ru.recoin.implement.events.chat.ChatCommandEvent;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.render.XRay;
import ru.recoin.common.util.other.Instance;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin implements QuickImports {

    @Inject(method = "onChunkData", at = @At("RETURN"))
    private void onChunkDataHook(ChunkDataS2CPacket packet, CallbackInfo ci) {
        if (ru.recoin.common.util.bot.BotSessions.isBackground()) return;
        if (mc.world == null) return;
        if (Main.getInstance().getBoxESPRepository().blocks.isEmpty()) return;
        scanChunk(mc.world.getChunk(packet.getChunkX(), packet.getChunkZ()), BlockUpdateEvent.Type.LOAD);
    }

    // RETURN достигается только в главном потоке, в момент применения пакета, поэтому порядок с пингами точный
    @Inject(method = "onPlayerActionResponse", at = @At("RETURN"))
    private void recoin$onPlayerActionResponse(net.minecraft.network.packet.s2c.play.PlayerActionResponseS2CPacket packet, CallbackInfo ci) {
        if (ru.recoin.common.util.bot.BotSessions.isBackground()) return;
        ru.recoin.implement.features.modules.movement.NoSlow noSlow =
                ru.recoin.implement.features.modules.movement.NoSlow.getInstance();
        if (noSlow != null && noSlow.isState()) noSlow.onServerUseConfirmed(packet);
    }

    @Inject(method = "onEntityTrackerUpdate", at = @At("RETURN"))
    private void recoin$onEntityTrackerUpdate(net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket packet, CallbackInfo ci) {
        if (ru.recoin.common.util.bot.BotSessions.isBackground()) return;
        ru.recoin.implement.features.modules.movement.NoSlow noSlow =
                ru.recoin.implement.features.modules.movement.NoSlow.getInstance();
        if (noSlow != null && noSlow.isState()) noSlow.onServerUseConfirmed(packet);
    }

    @Inject(method = "onUnloadChunk", at = @At("HEAD"))
    private void onUnloadChunkHook(UnloadChunkS2CPacket packet, CallbackInfo ci) {
        if (ru.recoin.common.util.bot.BotSessions.isBackground()) return;
        if (mc.world == null) return;
        Main.getInstance().getBoxESPRepository().removeChunk(packet.pos().x, packet.pos().z);
        XRay xray = Instance.get(XRay.class);
        if (xray != null) xray.removeChunk(packet.pos().x, packet.pos().z);
    }

    @Inject(method = "sendChatMessage(Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
    private void sendChatMessage(String string, CallbackInfo ci) {
        if ((Object) this == mc.getNetworkHandler()
                && ru.recoin.implement.features.modules.misc.Unhook.handleRestoreMessage(string)) {
            ci.cancel();
            return;
        }
        ChatEvent event = new ChatEvent(string);
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "onEntityStatus",
            at = @org.spongepowered.asm.mixin.injection.At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/world/ClientWorld;playSoundClient(DDDLnet/minecraft/sound/SoundEvent;Lnet/minecraft/sound/SoundCategory;FFZ)V"
            )
    )
    private void recoin$replaceTotemSound(ClientWorld world, double x, double y, double z, SoundEvent sound,
                                           SoundCategory category, float volume, float pitch, boolean useDistance,
                                           Operation<Void> original) {
        if (sound == SoundEvents.ITEM_TOTEM_USE && SoundManager.shouldReplaceCustomTotemSound()) {
            return;
        }
        original.call(world, x, y, z, sound, category, volume, pitch, useDistance);
    }

    @WrapMethod(method = "sendChatCommand(Ljava/lang/String;)V")
    private void recoin$sendChatCommand(String command, Operation<Void> original) {
        ChatCommandEvent event = new ChatCommandEvent(command);
        EventManager.callEvent(event);
        if (!event.isCancelled()) {
            original.call(event.getCommand());
        }
    }

    @Unique
    private void scanChunk(WorldChunk worldChunk, BlockUpdateEvent.Type type) {
        worldChunk.forEachBlockMatchingPredicate(
                state -> Main.getInstance().getBoxESPRepository().blocks.containsKey(state.getBlock()),
                (pos, state) -> EventManager.callEvent(new BlockUpdateEvent(
                        type == BlockUpdateEvent.Type.LOAD ? state : Blocks.AIR.getDefaultState(),
                        pos.toImmutable(),
                        type
                ))
        );
    }
}
