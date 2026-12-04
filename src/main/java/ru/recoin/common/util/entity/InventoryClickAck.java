package ru.recoin.common.util.entity;

import lombok.experimental.UtilityClass;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.world.ServerUtil;


@UtilityClass
public class InventoryClickAck implements QuickImports {
    private static final long QUIET_MS = 150L;
    private static final long MAX_WAIT_MS = 150L;

    private volatile boolean awaiting;
    private volatile long sentAt;
    private volatile int sentSyncId;
    private volatile long lastInventoryPacketAt;
    private Object connection;

    public void onSent(Packet<?> packet) {
        if (!(packet instanceof ClickSlotC2SPacket click)) return;
        checkConnection();
        sentSyncId = click.syncId();
        sentAt = System.currentTimeMillis();
        awaiting = true;
    }

    public void onReceived(Packet<?> packet) {
        if (!(packet instanceof ScreenHandlerSlotUpdateS2CPacket) && !(packet instanceof InventoryS2CPacket)) return;
        lastInventoryPacketAt = System.currentTimeMillis();
        awaiting = false;
    }

    public boolean pacing() {
        checkConnection();
        return ServerUtil.isSpaceTimes();
    }
    
    public boolean settled() {
        if (!pacing()) return true;
        long now = System.currentTimeMillis();
        if (awaiting && now - sentAt > MAX_WAIT_MS) awaiting = false;
        if (awaiting && now - sentAt < answerTimeoutMs()) return false;
        return now - lastInventoryPacketAt >= QUIET_MS || now - sentAt > MAX_WAIT_MS;
    }

    private long answerTimeoutMs() {
        long latency = 100L;
        if (mc.player != null && mc.getNetworkHandler() != null) {
            var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (entry != null) latency = entry.getLatency();
        }
        return Math.max(150L, Math.min(150L, latency + 00L));
    }

    private void checkConnection() {
        Object current = mc.getNetworkHandler();
        if (current != connection) {
            connection = current;
            awaiting = false;
        }
    }
}
