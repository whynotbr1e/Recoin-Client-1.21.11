package ru.recoin.mixins.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.wardentest.Class_1d497ace;
import ru.recoin.common.util.wardentest.Class_1f7ad3e8;
import ru.recoin.implement.features.modules.misc.WardenFly;
import ru.recoin.implement.features.modules.player.KTLeave;

@Mixin(value = ClientConnection.class, priority = 1100)
public abstract class WardenTestClientConnectionMixin {
   @Inject(method = "send(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"), cancellable = true)
   private void recoin$wtOutgoing(Packet<?> packet, CallbackInfo ci) {
      WardenFly mod = WardenFly.getInstance();
      if (mod == null || !mod.isState()) {
         return;
      }
      MinecraftClient mc = MinecraftClient.getInstance();
      ClientPlayNetworkHandler handler = mc.getNetworkHandler();
      if (handler != null && handler.getConnection() == (Object) this) {
         mod.outgoing(mc, packet);
         if (Class_1f7ad3e8.isFunTime(mc) && Class_1d497ace.current().方忿(handler, packet)) {
            ci.cancel();
         }
      }
   }

   @Inject(method = "handlePacket", at = @At("HEAD"), cancellable = true)
   private static void recoin$wtIncoming(Packet<?> packet, PacketListener listener, CallbackInfo ci) {
      if (listener instanceof ClientPlayNetworkHandler handler) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.getNetworkHandler() == handler) {
            KTLeave.onPacket(packet);
            WardenFly mod = WardenFly.getInstance();
            if (mod != null && mod.isState()
               && (mod.incoming(mc, packet) || Class_1f7ad3e8.isFunTime(mc) && Class_1d497ace.current().方忸(handler, packet))) {
               ci.cancel();
            }
         }
      }
   }
}
