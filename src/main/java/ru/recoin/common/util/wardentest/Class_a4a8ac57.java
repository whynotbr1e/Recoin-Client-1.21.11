package ru.recoin.common.util.wardentest;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.Packet;

public record Class_a4a8ac57(Packet<?> packet, ClientPlayNetworkHandler listener, long received) {

   public ClientPlayNetworkHandler listener() {
      return this.listener;
   }

   public long received() {
      return this.received;
   }
}
