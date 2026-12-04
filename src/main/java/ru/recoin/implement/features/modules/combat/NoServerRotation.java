package ru.recoin.implement.features.modules.combat;

import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.packet.PacketEvent;

public class NoServerRotation extends Module {
    public NoServerRotation() {
        super("No Server Rotation", "No Server Rotation", ModuleCategory.COMBAT);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mc.player == null) return;
        if (event.getType() == PacketEvent.Type.RECEIVE && event.getPacket() instanceof PlayerPositionLookS2CPacket packet) {
            packet.change().yaw = mc.player.getYaw();
            packet.change().pitch = mc.player.getPitch();
        }
    }
}
