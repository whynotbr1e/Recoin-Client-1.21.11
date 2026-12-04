package ru.recoin.implement.features.modules.misc;

import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.packet.PacketEvent;

public class NoSlotChange extends Module {
    public NoSlotChange() {
        super("NoSlotChange", "No Slot Change", ModuleCategory.MISC);
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (mc.player == null || mc.isInSingleplayer() || mc.player.age < 100) return;
        if (e.isReceive() && e.getPacket() instanceof UpdateSelectedSlotS2CPacket) e.cancel();
    }
}
