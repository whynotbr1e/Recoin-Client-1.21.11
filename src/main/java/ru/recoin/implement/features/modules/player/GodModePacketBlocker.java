package ru.recoin.implement.features.modules.player;

import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdatePlayerAbilitiesC2SPacket;

public final class GodModePacketBlocker {
    private static volatile ClientConnection blockedConnection;

    private GodModePacketBlocker() {
    }

    static void attach(ClientConnection connection) {
        blockedConnection = connection;
    }

    static void detach(ClientConnection connection) {
        if (blockedConnection == connection) blockedConnection = null;
    }

    public static boolean isBlocked(ClientConnection connection, Packet<?> packet) {
        ClientConnection current = blockedConnection;
        return current != null && connection == current && (packet instanceof PlayerMoveC2SPacket
                || packet instanceof PlayerInputC2SPacket
                || packet instanceof UpdatePlayerAbilitiesC2SPacket);
    }
}
