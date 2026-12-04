package ru.recoin.mixins.bot;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.DisconnectionInfo;
import net.minecraft.network.listener.ServerPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.ResourcePackStatusC2SPacket;
import net.minecraft.network.packet.s2c.common.ResourcePackRemoveS2CPacket;
import net.minecraft.network.packet.s2c.common.ResourcePackSendS2CPacket;
import net.minecraft.network.packet.s2c.common.ServerTransferS2CPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.bot.BotSession;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.bot.BotConnectionOwner;

import java.time.Duration;
import java.util.function.BooleanSupplier;

@Mixin(ClientCommonNetworkHandler.class)
public class BotClientCommonNetworkHandlerMixin implements BotConnectionOwner {
    @Shadow
    @Final
    protected ClientConnection connection;

    @Override
    public ClientConnection recoin$botConnection() { return connection; }

    @Inject(method = "accepts", at = @At("HEAD"), cancellable = true)
    private void recoin$rejectPreviousProtocol(Packet<?> packet, CallbackInfoReturnable<Boolean> cir) {
        if (connection.getPacketListener() != (Object) this) cir.setReturnValue(false);
    }

    @Unique private final Object recoin$queuedPacketLock = new Object();

    @WrapMethod(method = "send(Lnet/minecraft/network/packet/Packet;Ljava/util/function/BooleanSupplier;Ljava/time/Duration;)V")
    private void recoin$queuePacketSafely(Packet<? extends ServerPacketListener> packet, BooleanSupplier sendCondition,
                                         Duration expiry, Operation<Void> original) {
        synchronized (recoin$queuedPacketLock) {
            original.call(packet, sendCondition, expiry);
        }
    }

    @WrapMethod(method = "sendQueuedPackets")
    private void recoin$drainPacketsSafely(Operation<Void> original) {
        synchronized (recoin$queuedPacketLock) {
            original.call();
        }
    }

    @Inject(method = "onResourcePackSend", at = @At("HEAD"), cancellable = true)
    private void recoin$botResourcePack(ResourcePackSendS2CPacket packet, CallbackInfo ci) {
        if (!BotSessions.isBackgroundConnection(connection)) return;
        connection.send(new ResourcePackStatusC2SPacket(packet.id(), ResourcePackStatusC2SPacket.Status.ACCEPTED));
        connection.send(new ResourcePackStatusC2SPacket(packet.id(), ResourcePackStatusC2SPacket.Status.DOWNLOADED));
        connection.send(new ResourcePackStatusC2SPacket(packet.id(), ResourcePackStatusC2SPacket.Status.SUCCESSFULLY_LOADED));
        ci.cancel();
    }

    @Inject(method = "onResourcePackRemove", at = @At("HEAD"), cancellable = true)
    private void recoin$botResourcePackRemove(ResourcePackRemoveS2CPacket packet, CallbackInfo ci) {
        if (BotSessions.isBackgroundConnection(connection)) ci.cancel();
    }

    @Inject(method = "onServerTransfer", at = @At("HEAD"), cancellable = true)
    private void recoin$botTransfer(ServerTransferS2CPacket packet, CallbackInfo ci) {
        if (!BotSessions.isBackground()) return;
        if (BotSessions.transfer(packet.host(), packet.port())) ci.cancel();
    }

    @Inject(method = "onDisconnected", at = @At("HEAD"), cancellable = true)
    private void recoin$botDisconnected(DisconnectionInfo info, CallbackInfo ci) {
        if (BotSessions.isRetired((ClientCommonNetworkHandler) (Object) this)) {
            ci.cancel();
            return;
        }
        BotSession session = BotSessions.backgroundSessionOf((ClientCommonNetworkHandler) (Object) this);
        if (session == null) {
            BotSessions.onActiveDisconnected(info);
            return;
        }
        BotSessions.onBackgroundDisconnected(session, info);
        ci.cancel();
    }
}
