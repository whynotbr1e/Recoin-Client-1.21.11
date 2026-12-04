package ru.recoin.implement.features.modules.combat.killaura.attack;

import net.minecraft.block.Block;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.play.*;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.mixins.ClientPlayerInteractionManagerAccessor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ShardWallBypass implements QuickImports {
    private final Map<BlockPos, BlockAttempt> attempts = new HashMap<>();
    private final ArrayDeque<CommonPongC2SPacket> delayedPongs = new ArrayDeque<>();
    private ClientWorld world;
    private ClientPlayerEntity player;
    private ClientPlayNetworkHandler network;
    private Vec3d serverPosition;
    private float serverYaw, serverPitch;
    private boolean movementKnown, movementSent, teleportPending;
    private BlockPos abortedPos, breakingPos;
    private boolean breaking;
    private int acknowledgedSequence, interactions, attacks;
    private long movementTick, lastAttackTick = -1L;
    private long batch, batchCounter, batchStartTick;
    private int batchBlocks;
    private long releasedTick = -1L, nextBatchTick;
    private boolean holding, releaseAfterMovement;
    private long holdStartedAt, releaseMovementTick;
    private long lastCorrectionAt, lastAttributesAt;

    public synchronized void onPacket(PacketEvent event, boolean enabled) {
        if (event.isCancelled()) return;
        checkSession();
        Packet<?> packet = event.getPacket();
        if (event.isReceive()) {
            receive(packet);
            return;
        }
        if (!enabled) release();
        if (holding && packet instanceof CommonPongC2SPacket pong) {
            if (holdExpired()) {
                release();
            } else {
                delayedPongs.addLast(pong);
                event.cancel();
                return;
            }
        }
        if (packet instanceof TeleportConfirmC2SPacket) release();
        boolean movementBoundary = packet instanceof PlayerMoveC2SPacket ? !teleportPending
                : packet instanceof ClientTickEndC2SPacket && !movementSent;
        if (holding && releaseAfterMovement && movementBoundary) {
            trackSent(packet);
            network.getConnection().send(packet, null);
            event.cancel();
            release();
            return;
        }
        if (holding && lastAttributesAt >= holdStartedAt && packet instanceof ClientCommandC2SPacket command
                && (command.getMode() == ClientCommandC2SPacket.Mode.START_SPRINTING
                || command.getMode() == ClientCommandC2SPacket.Mode.STOP_SPRINTING)) {
            release();
        }
        trackSent(packet);
    }

    private void receive(Packet<?> packet) {
        if (packet instanceof GameJoinS2CPacket || packet instanceof PlayerRespawnS2CPacket) {
            reset();
            return;
        }
        if (packet instanceof PlayerActionResponseS2CPacket response) {
            acknowledgedSequence = Math.max(acknowledgedSequence, response.sequence());
        }
        boolean correction = packet instanceof ExplosionS2CPacket
                || packet instanceof PlayerPositionLookS2CPacket || packet instanceof PlayerAbilitiesS2CPacket;
        if (player != null) {
            correction |= packet instanceof EntityVelocityUpdateS2CPacket velocity && velocity.getEntityId() == player.getId();
            correction |= packet instanceof EntityStatusEffectS2CPacket effect && effect.getEntityId() == player.getId();
            correction |= packet instanceof RemoveEntityStatusEffectS2CPacket effect && effect.entityId() == player.getId();
            if (packet instanceof EntityAttributesS2CPacket attributes && attributes.getEntityId() == player.getId()) {
                lastAttributesAt = System.currentTimeMillis();
            }
        }
        if (correction) {
            lastCorrectionAt = System.currentTimeMillis();
            release();
        }
    }

    private void trackSent(Packet<?> packet) {
        if (packet instanceof TeleportConfirmC2SPacket) {
            teleportPending = true;
        } else if (packet instanceof PlayerMoveC2SPacket move && player != null) {
            Vec3d previous = serverPosition != null ? serverPosition : player.getEntityPos();
            serverPosition = new Vec3d(move.getX(previous.x), move.getY(previous.y), move.getZ(previous.z));
            serverYaw = move.getYaw(movementKnown ? serverYaw : player.getYaw());
            serverPitch = move.getPitch(movementKnown ? serverPitch : player.getPitch());
            movementKnown = true;
            if (teleportPending) {
                teleportPending = false;
            } else {
                movementSent = true;
                advanceMovementTick();
            }
        } else if (packet instanceof ClientTickEndC2SPacket) {
            if (!movementSent) advanceMovementTick();
            movementSent = false;
        } else if (packet instanceof PlayerActionC2SPacket action) {
            switch (action.getAction()) {
                case START_DESTROY_BLOCK -> {
                    breakingPos = action.getPos().toImmutable();
                    abortedPos = null;
                    breaking = true;
                    interactions++;
                }
                case ABORT_DESTROY_BLOCK -> {
                    abortedPos = action.getPos().toImmutable();
                    breaking = false;
                }
                case STOP_DESTROY_BLOCK -> {
                    if (action.getPos().equals(breakingPos)) breaking = false;
                    interactions++;
                }
                default -> {}
            }
        } else if (packet instanceof PlayerInteractBlockC2SPacket) {
            interactions++;
        } else if (packet instanceof PlayerInteractEntityC2SPacket) {
            attacks++;
        }
    }

    private void advanceMovementTick() {
        movementTick++;
        interactions = 0;
        attacks = 0;
    }

    public synchronized void sync(AttackPerpetrator.AttackPerpetratorConfigurable config, boolean fullBlocksOnly) {
        checkSession();
        maintain();
        if (config == null || player == null || world == null || network == null || mc.interactionManager == null) {
            release();
            return;
        }
        if (attacks > 0 || lastAttackTick == movementTick || !readySoon(config, 3)) return;
        var rotation = RotationController.INSTANCE.getRotation();
        if (rotation == null) return;
        WallTrace trace = trace(player.getEyePos(), rotation.toVector(), box(config), config.getMaximumRange(), fullBlocksOnly);
        if (trace == null || trace.blocked() || trace.blocks().isEmpty() || player.isUsingItem()) return;
        if (breaking && breakingPos != null) {
            var state = world.getBlockState(breakingPos);
            if (!state.isAir() && state.calcBlockBreakingDelta(player, world, breakingPos) < 1.0F) return;
        }
        boolean startBatch = batch == 0L && movementTick >= nextBatchTick && readySoon(config, 2)
                && (!player.isOnGround() ? player.getVelocity().y < 0.05D : !mc.options.jumpKey.isPressed());
        if (startBatch) {
            for (WallBlock block : trace.blocks()) {
                BlockAttempt attempt = attempts.get(block.pos());
                if (attempt != null && attempt.acknowledgedTick >= 0L && !canRetry(attempt)) {
                    startBatch = false;
                    break;
                }
            }
            if (startBatch && System.currentTimeMillis() - lastCorrectionAt >= 200L) {
                holding = true;
                releaseAfterMovement = false;
                holdStartedAt = System.currentTimeMillis();
                batch = ++batchCounter;
                batchStartTick = movementTick;
                batchBlocks = 0;
            }
        }
        var manager = (ClientPlayerInteractionManagerAccessor) mc.interactionManager;
        manager.invokeSyncSelectedSlot();
        for (WallBlock block : trace.blocks()) {
            BlockAttempt attempt = attempts.get(block.pos());
            if ((batch != 0L && attempt != null && attempt.batch == batch) || (attempt != null && !canRetry(attempt))) continue;
            if (batch != 0L && batchBlocks >= 4) return;
            if (!block.pos().equals(abortedPos)) {
                network.sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.ABORT_DESTROY_BLOCK,
                        block.pos(), Direction.DOWN));
            }
            manager.invokeSendSequencedPacket(world, sequence -> {
                attempts.put(block.pos(), new BlockAttempt(sequence, System.currentTimeMillis(), batch));
                return new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK,
                        block.pos(), block.side(), sequence);
            });
            if (batch != 0L) batchBlocks++;
        }
    }

    public synchronized boolean prepareAttack(AttackPerpetrator.AttackPerpetratorConfigurable config, boolean fullBlocksOnly) {
        checkSession();
        maintain();
        if (config == null || config.getTarget() == null || player == null || world == null
                || network == null || !movementKnown || interactions > 0) return false;
        Vec3d eye = serverPosition.add(0.0D, player.getEyeY() - player.getY(), 0.0D);
        Box box = box(config);
        WallTrace trace = trace(eye, Vec3d.fromPolar(serverPitch, serverYaw), box, config.getMaximumRange(), fullBlocksOnly);
        if (trace == null) {
            WallTrace centerTrace = trace(eye, box.getCenter().subtract(eye).normalize(), box,
                    config.getMaximumRange(), fullBlocksOnly);
            if (centerTrace == null || centerTrace.blocked() || !centerTrace.blocks().isEmpty()) return false;
        } else {
            if (trace.blocked()) return false;
            for (WallBlock block : trace.blocks()) {
                BlockAttempt attempt = attempts.get(block.pos());
                if (attempt == null) return false;
                boolean currentBatch = batch != 0L && holding
                        && (attempt.batch == batch || attempt.acknowledgedTick < 0L || attempt.acknowledgedTick > batchStartTick);
                if (!currentBatch && attempt.sequence <= acknowledgedSequence) return false;
            }
        }
        lastAttackTick = movementTick;
        if (batch != 0L) {
            releaseAfterMovement = true;
            releaseMovementTick = movementTick;
            batch = 0L;
            releasedTick = movementTick;
        }
        return true;
    }

    private Box box(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        return config.getBox() != null ? config.getBox() : config.getTarget().getBoundingBox();
    }

    private boolean readySoon(AttackPerpetrator.AttackPerpetratorConfigurable config, int ticks) {
        if (config.getAttackOwner() instanceof ru.recoin.implement.features.modules.combat.Aura aura
                && aura.getPvpMode().isSelected("1.8")) return true;
        return player.getAttackCooldownProgress(0.5F + ticks) >= 0.9F;
    }

    private boolean canRetry(BlockAttempt attempt) {
        return attempt.acknowledgedTick >= 0L && movementTick - attempt.acknowledgedTick >= 2L
                && movementTick > releasedTick;
    }

    private WallTrace trace(Vec3d eye, Vec3d direction, Box box, double range, boolean fullBlocksOnly) {
        if (box.contains(eye)) return new WallTrace(List.of(), false);
        var targetHit = box.raycast(eye, eye.add(direction.multiply(range)));
        if (targetHit.isEmpty()) return null;
        Vec3d end = targetHit.get();
        List<WallBlock> blocks = new ArrayList<>();
        boolean blocked = BlockView.raycast(eye, end, null, (context, pos) -> {
            var state = world.getBlockState(pos);
            if (state.isAir()) return null;
            var shape = state.getOutlineShape(world, pos);
            if (shape.isEmpty()) return null;
            var hit = shape.raycast(eye, end, pos);
            if (hit == null) return null;
            if (state.getHardness(world, pos) < 0.0F || (fullBlocksOnly
                    && (!Block.isShapeFullCube(shape) || !Block.isShapeFullCube(state.getCollisionShape(world, pos))))) {
                return Boolean.TRUE;
            }
            blocks.add(new WallBlock(pos.toImmutable(), hit.getSide()));
            return null;
        }, context -> Boolean.FALSE);
        return new WallTrace(blocks, blocked);
    }

    public synchronized void tick(boolean active) {
        checkSession();
        maintain();
        if (!active) release();
    }

    private void maintain() {
        if (holding && (holdExpired() || releaseAfterMovement && movementTick > releaseMovementTick)) release();
        if (batch != 0L && !holding) {
            batch = 0L;
            releasedTick = movementTick;
            nextBatchTick = movementTick + 4L;
        }
        long now = System.currentTimeMillis();
        attempts.values().removeIf(attempt -> {
            if (attempt.acknowledgedTick < 0L && attempt.sequence <= acknowledgedSequence) {
                attempt.acknowledgedTick = movementTick;
            }
            if (batch != 0L && attempt.batch == batch) return false;
            return attempt.acknowledgedTick < 0L ? now - attempt.sentAt > 30_000L
                    : movementTick - attempt.acknowledgedTick > 40L;
        });
    }

    private boolean holdExpired() {
        return lastCorrectionAt >= holdStartedAt || System.currentTimeMillis() - holdStartedAt > 250L;
    }

    private void release() {
        holding = false;
        releaseAfterMovement = false;
        while (!delayedPongs.isEmpty()) {
            CommonPongC2SPacket pong = delayedPongs.removeFirst();
            if (network != null && network == mc.getNetworkHandler() && network.getConnection().isOpen()) {
                network.getConnection().send(pong, null);
            }
        }
    }

    private void checkSession() {
        if (world != mc.world || player != mc.player || network != mc.getNetworkHandler()) reset();
    }

    public synchronized void reset() {
        release();
        attempts.clear();
        world = mc.world;
        player = mc.player;
        network = mc.getNetworkHandler();
        serverPosition = null;
        movementKnown = false;
        movementSent = false;
        teleportPending = false;
        abortedPos = null;
        breakingPos = null;
        breaking = false;
        acknowledgedSequence = 0;
        interactions = 0;
        attacks = 0;
        movementTick = 0L;
        lastAttackTick = -1L;
        batch = 0L;
        batchCounter = 0L;
        batchBlocks = 0;
        releasedTick = -1L;
        nextBatchTick = 0L;
        lastCorrectionAt = 0L;
        lastAttributesAt = 0L;
    }

    private static final class BlockAttempt {
        final int sequence;
        final long sentAt, batch;
        long acknowledgedTick = -1L;

        BlockAttempt(int sequence, long sentAt, long batch) {
            this.sequence = sequence;
            this.sentAt = sentAt;
            this.batch = batch;
        }
    }

    private record WallBlock(BlockPos pos, Direction side) {}
    private record WallTrace(List<WallBlock> blocks, boolean blocked) {}
}
