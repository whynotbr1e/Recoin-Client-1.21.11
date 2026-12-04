package ru.recoin.implement.features.modules.misc;

import net.minecraft.network.packet.c2s.common.ResourcePackStatusC2SPacket;
import net.minecraft.network.packet.s2c.common.ResourcePackSendS2CPacket;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.packet.PacketEvent;

public final class RPSpoofer extends Module {
    public RPSpoofer() {
        super("RPSpoofer", "RP Spoofer", ModuleCategory.MISC);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isReceive() || !(event.getPacket() instanceof ResourcePackSendS2CPacket packet)) return;
        event.cancel();
        mc.execute(() -> {
            if (mc.getNetworkHandler() == null) return;
            mc.getNetworkHandler().sendPacket(new ResourcePackStatusC2SPacket(
                    packet.id(), ResourcePackStatusC2SPacket.Status.ACCEPTED));
            mc.getNetworkHandler().sendPacket(new ResourcePackStatusC2SPacket(
                    packet.id(), ResourcePackStatusC2SPacket.Status.DOWNLOADED));
            mc.getNetworkHandler().sendPacket(new ResourcePackStatusC2SPacket(
                    packet.id(), ResourcePackStatusC2SPacket.Status.SUCCESSFULLY_LOADED));
        });
    }
}
