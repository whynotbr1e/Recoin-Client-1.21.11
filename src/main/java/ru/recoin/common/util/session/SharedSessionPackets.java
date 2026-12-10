package ru.recoin.common.util.session;

import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.*;

/** Only player actions change ownership. Each connection handles its own protocol acknowledgements. */
final class SharedSessionPackets {
    private SharedSessionPackets() {}

    static boolean isPlayerInput(Packet<?> packet) {
        return packet instanceof PlayerMoveC2SPacket
                || packet instanceof PlayerInputC2SPacket
                || packet instanceof VehicleMoveC2SPacket
                || packet instanceof BoatPaddleStateC2SPacket
                || packet instanceof PlayerActionC2SPacket
                || packet instanceof PlayerInteractBlockC2SPacket
                || packet instanceof PlayerInteractEntityC2SPacket
                || packet instanceof PlayerInteractItemC2SPacket
                || packet instanceof HandSwingC2SPacket
                || packet instanceof UpdateSelectedSlotC2SPacket
                || packet instanceof ClientCommandC2SPacket
                || packet instanceof ClientStatusC2SPacket
                || packet instanceof ClickSlotC2SPacket
                || packet instanceof CloseHandledScreenC2SPacket
                || packet instanceof CreativeInventoryActionC2SPacket
                || packet instanceof ButtonClickC2SPacket
                || packet instanceof CraftRequestC2SPacket
                || packet instanceof PickItemFromBlockC2SPacket
                || packet instanceof PickItemFromEntityC2SPacket
                || packet instanceof SelectMerchantTradeC2SPacket
                || packet instanceof RenameItemC2SPacket
                || packet instanceof UpdateBeaconC2SPacket
                || packet instanceof UpdateSignC2SPacket
                || packet instanceof BookUpdateC2SPacket
                || packet instanceof BundleItemSelectedC2SPacket;
    }
}
