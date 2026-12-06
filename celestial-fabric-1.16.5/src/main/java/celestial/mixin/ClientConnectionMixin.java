package celestial.mixin;

import celestial.CelestialClient;
import celestial.event.Events;
import io.netty.channel.ChannelHandlerContext;
import io.netty.util.concurrent.Future;
import io.netty.util.concurrent.GenericFutureListener;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientConnection.class)
public abstract class ClientConnectionMixin {
    @Inject(method = "send(Lnet/minecraft/network/Packet;Lio/netty/util/concurrent/GenericFutureListener;)V", at = @At("HEAD"), cancellable = true)
    private void celestial$onSendPacket(Packet<?> packet, GenericFutureListener<? extends Future<? super Void>> callback, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        Events.PacketEvent event = CelestialClient.INSTANCE.eventBus.post(new Events.PacketEvent(packet, Events.PacketEvent.Direction.SEND));
        if (event.isCancelled()) ci.cancel();
    }

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void celestial$onReceivePacket(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        Events.PacketEvent event = CelestialClient.INSTANCE.eventBus.post(new Events.PacketEvent(packet, Events.PacketEvent.Direction.RECEIVE));
        if (event.isCancelled()) ci.cancel();
    }
}
