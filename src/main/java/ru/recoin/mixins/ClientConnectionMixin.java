package ru.recoin.mixins;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.session.SharedSession;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.player.GodModePacketBlocker;

@Mixin(ClientConnection.class)
public class ClientConnectionMixin {
    @Inject(method = "exceptionCaught", at = @At("HEAD"))
    private void recoin$recordNetworkFailure(ChannelHandlerContext context, Throwable error, CallbackInfo ci) {
        if (error instanceof java.util.ConcurrentModificationException
                || error.getCause() instanceof java.util.ConcurrentModificationException) {
            ru.recoin.common.util.logger.LoggerUtil.error("[Network] ConcurrentModificationException in connection", error);
        }
    }

    @Inject(method = "handlePacket", at = @At("HEAD"), cancellable = true)
    private static <T extends PacketListener> void handlePacketPre(Packet<T> packet, PacketListener listener, CallbackInfo info) {
        if (BotSessions.backgroundSessionOf(listener) != null || SharedSession.isSessionListener(listener)) return;
        SharedSession.recordConfig(packet, listener);
        PacketEvent packetEvent = new PacketEvent(packet, PacketEvent.Type.RECEIVE);
        EventManager.callEvent(packetEvent);
        if (packetEvent.isCancelled()) {
            info.cancel();
        }
    }

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"),cancellable = true)
    private void sendPre(Packet<?> packet, CallbackInfo info) {
        if (!BotSessions.isBackground() && BotSessions.isBackgroundConnection((ClientConnection) (Object) this)) return;
        if (SharedSession.isFriendConnection((ClientConnection) (Object) this)) return;
        PacketEvent packetEvent = new PacketEvent(packet, PacketEvent.Type.SEND);
        EventManager.callEvent(packetEvent);
        if (packetEvent.isCancelled()) {
            info.cancel();
        }
    }

    @Inject(method = {
            "send(Lnet/minecraft/network/packet/Packet;Lio/netty/channel/ChannelFutureListener;Z)V",
            "sendImmediately(Lnet/minecraft/network/packet/Packet;Lio/netty/channel/ChannelFutureListener;Z)V"
    }, at = @At("HEAD"), cancellable = true)
    private void recoin$blockGodModeMovement(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo info) {
        if (GodModePacketBlocker.isBlocked((ClientConnection) (Object) this, packet)
                || SharedSession.blockHostPacket((ClientConnection) (Object) this, packet)) info.cancel();
    }

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;Lio/netty/channel/ChannelFutureListener;Z)V",
            at = @At("HEAD"))
    private void recoin$trackInventoryClicks(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo info) {
        ru.recoin.common.util.entity.InventoryClickAck.onSent(packet);
    }
}
