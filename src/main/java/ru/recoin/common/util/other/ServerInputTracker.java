package ru.recoin.common.util.other;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.s2c.play.AdvancementUpdateS2CPacket;
import net.minecraft.util.PlayerInput;

@UtilityClass
public class ServerInputTracker {
    private volatile PlayerInput lastInput = PlayerInput.DEFAULT;
    private volatile boolean serverSprinting;

    public void onPacketSend(Packet<?> packet) {
        if (packet instanceof PlayerInputC2SPacket input) {
            lastInput = input.input();
        }
        if (packet instanceof ClientCommandC2SPacket command) {
            if (command.getMode() == ClientCommandC2SPacket.Mode.START_SPRINTING) serverSprinting = true;
            if (command.getMode() == ClientCommandC2SPacket.Mode.STOP_SPRINTING) serverSprinting = false;
        }
    }

    public void onPacketReceive(Packet<?> packet) {
        if (packet instanceof AdvancementUpdateS2CPacket update && update.shouldClearCurrent()) {
            lastInput = PlayerInput.DEFAULT;
            serverSprinting = false;
        }
    }

    public boolean isStandingStill() {
        MinecraftClient client = MinecraftClient.getInstance();
        boolean swimming = client.player != null && client.player.isSwimming() && client.player.isOnGround();
        PlayerInput input = lastInput;
        boolean moving = input.forward() || input.backward() || input.left() || input.right() || input.jump() || input.sneak();
        return !moving && (!serverSprinting || swimming);
    }
}
