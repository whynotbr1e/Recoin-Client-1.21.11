package ru.recoin.implement.features.modules.movement;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.player.TickEvent;

public final class AutoFly extends Module {
    private transient ClientPlayerEntity trackedPlayer;
    private transient boolean wasWearingElytra;

    public AutoFly() {
        super("AutoFly", "AutoFly", ModuleCategory.MOVEMENT);
    }

    @Override
    public void activate() {
        trackedPlayer = null;
        wasWearingElytra = false;
        super.activate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.getNetworkHandler() == null) {
            trackedPlayer = null;
            wasWearingElytra = false;
            return;
        }

        if (trackedPlayer != mc.player) {
            trackedPlayer = mc.player;
            wasWearingElytra = false;
        }

        boolean wearingElytra = mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
        if (wearingElytra && !wasWearingElytra) {
            mc.player.networkHandler.sendChatCommand("fly");
            mc.player.networkHandler.sendChatCommand("flyspeed 10");
        }
        wasWearingElytra = wearingElytra;
    }
}
