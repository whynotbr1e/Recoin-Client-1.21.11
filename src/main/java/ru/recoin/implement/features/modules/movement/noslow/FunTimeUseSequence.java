package ru.recoin.implement.features.modules.movement.noslow;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.common.CommonPingS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import ru.recoin.mixins.LivingEntityFlagsAccessor;

import java.util.ArrayDeque;
import java.util.concurrent.TimeUnit;

public final class FunTimeUseSequence {
    private enum Stage { IDLE, WAIT_USE, WAIT_RELEASE, WAIT_METADATA, RESTART, WAIT_BOUNDARY, ACTIVE, DRAIN }

    private final MinecraftClient client = MinecraftClient.getInstance();
    private final ArrayDeque<CommonPongC2SPacket> pongs = new ArrayDeque<>();
    private Stage stage = Stage.IDLE;
    private ClientPlayerEntity player;
    private ClientWorld world;
    private ClientPlayNetworkHandler network;
    private Hand hand;
    private Integer lastPing;
    private Integer boundaryPing;
    private boolean internalAction;
    private boolean released;
    private boolean restarted;
    private boolean boundaryReached;
    private boolean movementSent;
    private boolean packetsAfterMovement;
    private boolean flushing;
    private long deadline;

    public synchronized boolean startUse(int prepareMs) {
        if (internalAction) return false;
        if (stage != Stage.IDLE && !validContext()) reset(false);
        if (stage != Stage.IDLE) return true;
        var current = client.player;
        if (current != null && client.world != null && client.getNetworkHandler() != null
                && client.interactionManager != null && client.currentScreen == null
                && !client.interactionManager.isBreakingBlock() && current.isAlive() && !current.isSpectator()
                && !current.hasVehicle() && !current.isUsingItem()
                && (supported(current.getMainHandStack()) || supported(current.getOffHandStack()))) {
            player = current;
            world = client.world;
            network = client.getNetworkHandler();
            deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(prepareMs);
            stage = Stage.WAIT_USE;
        }
        return false;
    }

    public synchronized boolean bypassesSlowdown() {
        return (stage == Stage.WAIT_METADATA || stage == Stage.RESTART || stage == Stage.ACTIVE)
                && validContext() && usingSameHand();
    }

    public synchronized void incoming(Packet<?> packet) {
        if (stage == Stage.IDLE || stage == Stage.DRAIN) return;
        if (!validContext()) {
            reset(false);
        } else if (packet instanceof PlayerPositionLookS2CPacket || packet instanceof PlayerRespawnS2CPacket
                || packet instanceof EntityDamageS2CPacket damage && damage.entityId() == player.getId()) {
            reset(true);
        } else if (stage == Stage.WAIT_METADATA) {
            if (packet instanceof CommonPingS2CPacket ping && isTransaction(ping.getParameter())) {
                lastPing = ping.getParameter();
            } else if (packet instanceof EntityTrackerUpdateS2CPacket update && update.id() == player.getId() && lastPing != null) {
                int flagsId = LivingEntityFlagsAccessor.recoin$livingFlags().id();
                for (var entry : update.trackedValues()) {
                    if (entry.id() == flagsId && entry.value() instanceof Byte flags && (flags & 1) == 0) {
                        boundaryPing = lastPing;
                        stage = Stage.RESTART;
                        break;
                    }
                }
            }
        }
    }

    public synchronized boolean outgoing(Packet<?> packet) {
        if (stage == Stage.IDLE || flushing) return false;
        if (!validContext()) {
            reset(false);
            return false;
        }
        if (packet instanceof CommonPongC2SPacket pong && isTransaction(pong.getParameter())) {
            if (pongs.size() < 128) {
                pongs.addLast(pong);
                return true;
            }
            finish(true);
            return false;
        }
        if (stage != Stage.DRAIN && !internalAction && (packet instanceof UpdateSelectedSlotC2SPacket
                || packet instanceof PlayerInteractItemC2SPacket && stage != Stage.WAIT_USE
                || packet instanceof PlayerActionC2SPacket action && (action.getAction() == PlayerActionC2SPacket.Action.RELEASE_USE_ITEM
                || action.getAction() == PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND))) reset(true);
        return false;
    }

    public synchronized void accepted(ClientConnection connection, Packet<?> packet) {
        if (stage == Stage.IDLE || !validContext() || connection != network.getConnection() || packet instanceof CommonPongC2SPacket) return;
        if (packet instanceof PlayerMoveC2SPacket) {
            packetsAfterMovement = false;
            boundaryReached = movementSent = true;
        } else if (packet instanceof ClientTickEndC2SPacket) {
            if (!movementSent) {
                packetsAfterMovement = false;
                boundaryReached = true;
            }
            movementSent = false;
        } else packetsAfterMovement = true;

        if (packet instanceof PlayerInteractItemC2SPacket use) {
            if (stage == Stage.WAIT_USE && supported(player.getStackInHand(use.getHand()))) {
                hand = use.getHand();
                stage = Stage.WAIT_RELEASE;
            } else if (stage == Stage.RESTART && internalAction && use.getHand() == hand) restarted = true;
        } else if (stage == Stage.WAIT_METADATA && internalAction && packet instanceof PlayerActionC2SPacket action
                && action.getAction() == PlayerActionC2SPacket.Action.RELEASE_USE_ITEM) released = true;
    }

    public synchronized void beforeTick(boolean enabled) {
        if (stage == Stage.IDLE) return;
        if (!validContext()) {
            reset(false);
            return;
        }
        movementSent = false;
        if (!enabled) reset(true);
        if (stage == Stage.IDLE || stage == Stage.DRAIN) return;
        if (client.interactionManager == null || client.currentScreen != null || !player.isAlive()
                || player.hasVehicle() || !client.options.useKey.isPressed()) {
            reset(true);
            return;
        }
        if (System.nanoTime() - deadline >= 0L) {
            boolean restore = released && (stage == Stage.WAIT_METADATA || stage == Stage.RESTART)
                    && usingSameHand() && supported(player.getStackInHand(hand));
            var previousPlayer = player;
            var previousHand = hand;
            reset(true);
            if (restore) {
                previousPlayer.stopUsingItem();
                client.interactionManager.interactItem(previousPlayer, previousHand);
            }
        } else if (stage == Stage.WAIT_RELEASE && usingSameHand()) {
            stage = Stage.WAIT_METADATA;
            internalAction = true;
            try {
                network.sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, Direction.DOWN));
            } finally { internalAction = false; }
            if (!released) reset(true);
        } else if (stage == Stage.RESTART && pongs.stream().anyMatch(pong -> boundaryPing != null && pong.getParameter() == boundaryPing)) {
            player.stopUsingItem();
            internalAction = true;
            try { client.interactionManager.interactItem(player, hand); }
            finally { internalAction = false; }
            if (restarted && usingSameHand()) {
                boundaryReached = false;
                stage = Stage.WAIT_BOUNDARY;
            } else reset(true);
        } else if (stage == Stage.ACTIVE && (!usingSameHand() || finishingFood())) reset(true);
    }

    public synchronized void afterMovement() {
        if (stage != Stage.DRAIN && stage != Stage.WAIT_BOUNDARY) return;
        if (!validContext()) {
            reset(false);
            return;
        }
        boolean safeBoundary = boundaryReached && !packetsAfterMovement;
        if (stage == Stage.WAIT_BOUNDARY) {
            if (safeBoundary) {
                flush(boundaryPing);
                deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(2500);
                stage = Stage.ACTIVE;
            }
        } else if (safeBoundary || System.nanoTime() - deadline >= 0L) finish(true);
    }

    public synchronized void reset(boolean sendQueued) {
        boolean send = sendQueued && validContext();
        if (send && !pongs.isEmpty() && packetsAfterMovement) {
            if (stage != Stage.DRAIN) {
                deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(2500);
                stage = Stage.DRAIN;
            }
        } else finish(send);
    }

    private void finish(boolean send) {
        stage = Stage.IDLE;
        if (send) flush(null);
        pongs.clear();
        player = null;
        world = null;
        network = null;
        hand = null;
        lastPing = boundaryPing = null;
        internalAction = released = restarted = boundaryReached = movementSent = packetsAfterMovement = false;
    }

    private void flush(Integer until) {
        flushing = true;
        try {
            while (!pongs.isEmpty() && network.getConnection().isOpen()) {
                var pong = pongs.removeFirst();
                network.getConnection().send(pong, null);
                if (until != null && pong.getParameter() == until) break;
            }
        } finally { flushing = false; }
    }

    private boolean validContext() {
        return player != null && player == client.player && world == client.world && network == client.getNetworkHandler()
                && network.getConnection().isOpen();
    }

    private boolean usingSameHand() {
        return player.isUsingItem() && player.getActiveHand() == hand;
    }

    private boolean finishingFood() {
        UseAction action = player.getActiveItem().getUseAction();
        return (action == UseAction.EAT || action == UseAction.DRINK) && player.getItemUseTimeLeft() <= 4;
    }

    private static boolean supported(ItemStack stack) {
        UseAction action = stack.getUseAction();
        return !stack.isEmpty() && (action == UseAction.EAT || action == UseAction.DRINK || action == UseAction.BLOCK);
    }

    private static boolean isTransaction(int id) {
        return id >= -32767 && id <= 0;
    }
}
