package ru.recoin.mixins.bot;

import net.minecraft.network.PacketApplyBatcher;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSession;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(PacketApplyBatcher.class)
public class BotPacketApplyBatcherMixin {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private <T extends PacketListener> void recoin$routeBotPacket(T listener, Packet<T> packet, CallbackInfo ci) {
        if (BotSessions.isRetired(listener)) {
            ci.cancel();
            return;
        }
        BotSession session = BotSessions.backgroundSessionOf(listener);
        if (session == null) return;
        BotSessions.queuePacket(session, listener, packet);
        ci.cancel();
    }
}
