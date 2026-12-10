package ru.recoin.mixins;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.session.SharedSession;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.player.GodModePacketBlocker;

@Mixin(ClientConnection.class)
public class ClientConnectionMixin implements ru.recoin.api.accessor.FunTimeLookAccess {
    @Unique
    private volatile ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeSentLook recoin$sentLook;

    @Override
    public ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeLook recoin$funTimeLook(long now) {
        var look = recoin$sentLook;
        return look == null ? null : look.at(now);
    }

    @Inject(method = "sendInternal", at = @At("TAIL"))
    private void recoin$captureFunTimeLook(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
        float yaw;
        float pitch;
        if (packet instanceof net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket move && move.changesLook()) {
            yaw = move.getYaw(0.0F);
            pitch = move.getPitch(0.0F);
        } else if (packet instanceof net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket use) {
            yaw = use.getYaw();
            pitch = use.getPitch();
        } else return;
        if (Float.isFinite(yaw) && Float.isFinite(pitch)) {
            recoin$sentLook = ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeSentLook.update(
                    recoin$sentLook, new ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeLook(yaw, pitch),
                    System.nanoTime(), false);
        }
    }

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"))
    private void recoin$clearFunTimeLook(ChannelHandlerContext context, Packet<?> packet, CallbackInfo ci) {
        if (packet instanceof net.minecraft.network.packet.s2c.play.GameJoinS2CPacket
                || packet instanceof net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket
                || packet instanceof net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket) recoin$sentLook = null;
    }
    @Unique
    private static ru.recoin.implement.features.modules.movement.NoSlow recoin$noSlow() {
        var main = ru.recoin.core.Main.getInstance();
        return main == null || main.getModuleProvider() == null ? null
                : ru.recoin.implement.features.modules.movement.NoSlow.getInstance();
    }

    @Unique
    private static ru.recoin.implement.features.modules.movement.AirStuck recoin$airStuck() {
        var main = ru.recoin.core.Main.getInstance();
        return main == null || main.getModuleProvider() == null ? null
                : ru.recoin.implement.features.modules.movement.AirStuck.getInstance();
    }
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
        var client = net.minecraft.client.MinecraftClient.getInstance();
        var main = ru.recoin.core.Main.getInstance();
        if (main != null && main.getModuleProvider() != null) {
            var backTrack = ru.recoin.implement.features.modules.combat.BackTrack.getInstance();
            if (backTrack != null && backTrack.interceptFunTimePacket(packet, listener)) {
                info.cancel();
                return;
            }
        }
        if (listener == client.getNetworkHandler()) {
            var noSlow = recoin$noSlow();
            if (noSlow != null) noSlow.funTime.incoming(packet);
            var airStuck = recoin$airStuck();
            if (airStuck != null) airStuck.onTestServerPacket(packet);
        }
        PacketEvent packetEvent = new PacketEvent(packet, PacketEvent.Type.RECEIVE);
        EventManager.callEvent(packetEvent);
        if (packetEvent.isCancelled()) {
            info.cancel();
        }
    }

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;Lio/netty/channel/ChannelFutureListener;Z)V", at = @At("RETURN"))
    private void recoin$funTimePacketAccepted(Packet<?> packet, ChannelFutureListener listener, boolean flush, CallbackInfo ci) {
        if (BotSessions.isBackground()) return;
        var noSlow = recoin$noSlow();
        if (noSlow != null) noSlow.funTime.accepted((ClientConnection) (Object) this, packet);
    }

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"),cancellable = true)
    private void sendPre(Packet<?> packet, CallbackInfo info) {
        if (!BotSessions.isBackground() && BotSessions.isBackgroundConnection((ClientConnection) (Object) this)) return;
        if (SharedSession.isFriendConnection((ClientConnection) (Object) this)) return;
        var airStuck = recoin$airStuck();
        if (airStuck != null && !BotSessions.isBackground()
                && net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler() != null
                && (Object) this == net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler().getConnection()
                && airStuck.onTestReleaseOutgoing(packet)) {
            info.cancel();
            return;
        }
        PacketEvent packetEvent = new PacketEvent(packet, PacketEvent.Type.SEND);
        EventManager.callEvent(packetEvent);
        var noSlow = recoin$noSlow();
        if (!packetEvent.isCancelled() && noSlow != null && !BotSessions.isBackground()
                && net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler() != null
                && (Object) this == net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler().getConnection()
                && noSlow.funTime.outgoing(packet)) packetEvent.cancel();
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
        if (!BotSessions.isBackground()
                && net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler() != null
                && (Object) this == net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler().getConnection()) {
            var airStuck = recoin$airStuck();
            if (airStuck != null) {
                airStuck.onTestPacketAccepted(packet);
                airStuck.onRakejTestPacketSent(packet);
            }
        }
    }
}
