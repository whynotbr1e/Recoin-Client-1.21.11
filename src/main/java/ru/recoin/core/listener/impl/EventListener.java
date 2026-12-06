package ru.recoin.core.listener.impl;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.item.CooldownReadyNotifier;
import ru.recoin.common.util.stats.ClientStats;
import ru.recoin.common.util.warden.HumanMovementProfile;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.core.Main;
import ru.recoin.core.listener.Listener;
import ru.recoin.implement.events.item.UsingItemEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.GlobalTickEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.ai.NeuroRotation;

import java.util.List;

public class EventListener implements Listener {
    public static boolean serverSprint;
    public static int selectedSlot;

    @EventHandler
    public void onTick(TickEvent e) {
        ClientStats.tick(MinecraftClient.getInstance());
        ServerUtil.tick();
        NeuroRotation.tickRecording();        HumanMovementProfile.INSTANCE.record();
        PlayerInventoryComponent.tick();
        CooldownReadyNotifier.INSTANCE.tick();
        List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().draggable();
        for (int i = 0; i < draggables.size(); i++) {
            draggables.get(i).tick();
        }
    }

    @EventHandler
    public void onGlobalTick(GlobalTickEvent e) {
        Main.getInstance().getAttackPerpetrator().tick();
    }

    @EventHandler
    public void onPostMotion(PostMotionEvent e) {
        Main.getInstance().getAttackPerpetrator().onPostMotion();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!event.isPre()) ClientStats.countHit();
        NeuroRotation.onAttack(event);
        List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().draggable();
        for (int i = 0; i < draggables.size(); i++) {
            draggables.get(i).attack(event);
        }
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        switch (e.getPacket()) {
            case ClientCommandC2SPacket command -> serverSprint = switch (command.getMode()) {
                case ClientCommandC2SPacket.Mode.START_SPRINTING -> true;
                case ClientCommandC2SPacket.Mode.STOP_SPRINTING -> false;
                default -> serverSprint;
            };
            case UpdateSelectedSlotC2SPacket slot -> selectedSlot = slot.getSelectedSlot();
            case EntityStatusS2CPacket status when e.isReceive() && status.getStatus() == 35 -> {
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.world != null && client.player != null && status.getEntity(client.world) == client.player) {
                    ClientStats.countTotem();
                }
            }
            default -> {}
        }
        ServerUtil.packet(e);
        if (e.isReceive()) {
            ru.recoin.common.util.entity.InventoryClickAck.onReceived(e.getPacket());
        }
        Main.getInstance().getAttackPerpetrator().onPacket(e);
        List<AbstractDraggable> draggables = Main.getInstance().getDraggableRepository().draggable();
        for (int i = 0; i < draggables.size(); i++) {
            draggables.get(i).packet(e);
        }
    }

    @EventHandler
    public void onUsingItemEvent(UsingItemEvent e) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (e.getType() == ru.recoin.api.event.types.EventType.START && e.getHand() != null && client.player != null) {
            CooldownReadyNotifier.INSTANCE.remember(client.player.getStackInHand(e.getHand()));
        }
        Main.getInstance().getAttackPerpetrator().onUsingItem(e);
    }
}
