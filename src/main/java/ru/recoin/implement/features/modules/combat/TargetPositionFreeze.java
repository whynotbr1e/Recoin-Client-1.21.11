package ru.recoin.implement.features.modules.combat;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPosition;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TrackedPosition;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.common.CustomPayloadS2CPacket;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.common.KeepAliveS2CPacket;
import net.minecraft.network.packet.s2c.play.BundleS2CPacket;
import net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EnterReconfigurationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionSyncS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.ProfilelessChatMessageS2CPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.mixins.EntityS2CPacketAccessor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

final class TargetPositionFreeze implements QuickImports {
    enum Mode {
        OFF, AURA, AIR_STUCK
    }

    private static final double AURA_START_RANGE_SQUARED = 3.0D * 3.0D;
    private static final double AURA_RELEASE_OFFSET_SQUARED = 5.0D * 5.0D;
    private static final double AIR_STUCK_START_RANGE_SQUARED = 2.7D * 2.7D;
    private static final long MAX_FREEZE_NANOS = 55_000_000_000L;
    private static final long RESUME_DELAY_NANOS = 100_000_000L;
    private static final int MAX_DELAYED_PACKETS = 4096;

    private final Object lock = new Object();
    private final ArrayDeque<Packet<?>> delayedPackets = new ArrayDeque<>();
    private LivingEntity frozenTarget;
    private ClientWorld world;
    private Entity player;
    private ClientPlayNetworkHandler handler;
    private EntityPosition serverState;
    private TrackedPosition serverTracker;
    private long startedAt;
    private long resumeAt;

    boolean isHolding(Entity target) {
        synchronized (lock) {
            return target != null && target == frozenTarget && isSameSession();
        }
    }

    void update(LivingEntity target, Mode mode) {
        synchronized (lock) {
            if (mode == Mode.OFF || mc.player == null || mc.world == null
                    || !mc.player.isAlive() || target == null || !target.isAlive() || target.isRemoved()
                    || target == mc.player || mc.world.getEntityById(target.getId()) != target) {
                release(true);
                return;
            }
            long now = System.nanoTime();
            if (frozenTarget != null) {
                if (frozenTarget != target || !isSameSession()
                        || now - startedAt >= MAX_FREEZE_NANOS || hasReachedReleaseOffset(mode)) {
                    release(true);
                }
                return;
            }
            if (now < resumeAt || mc.getNetworkHandler() == null) return;
            Box targetBox = target.getBoundingBox();
            Vec3d eyePosition = mc.player.getEyePos();
            double startRangeSquared = mode == Mode.AURA ? AURA_START_RANGE_SQUARED : AIR_STUCK_START_RANGE_SQUARED;
            if (targetBox.squaredMagnitude(eyePosition) > startRangeSquared) return;
            Vec3d trackedPosition = target.getTrackedPosition().getPos();
            if (mode == Mode.AURA) {
                Vec3d offset = trackedPosition.subtract(target.getEntityPos());
                if (offset.lengthSquared() >= AURA_RELEASE_OFFSET_SQUARED
                        || targetBox.offset(offset).squaredMagnitude(eyePosition) > startRangeSquared) return;
            }
            frozenTarget = target;
            world = mc.world;
            player = mc.player;
            handler = mc.getNetworkHandler();
            serverTracker = new TrackedPosition();
            serverTracker.setPos(trackedPosition);
            serverState = new EntityPosition(trackedPosition,
                    target.getVelocity(), target.getYaw(), target.getPitch());
            startedAt = now;
            if (target.getInterpolator() != null) target.getInterpolator().clear();
        }
    }

    void onPacket(PacketEvent event, Mode mode) {
        synchronized (lock) {
            if (frozenTarget == null || event.isCancelled()) return;
            if (mode == Mode.OFF) {
                release(true);
                return;
            }
            Packet<?> packet = event.getPacket();
            if (packet instanceof BundleS2CPacket bundle) {
                ClientPlayNetworkHandler bundleHandler = handler;
                List<Packet<? super ClientPlayPacketListener>> remaining = new ArrayList<>();
                boolean held = false;
                for (Packet<? super ClientPlayPacketListener> nested : bundle.getPackets()) {
                    PacketEvent nestedEvent = new PacketEvent(nested, PacketEvent.Type.RECEIVE);
                    onPacket(nestedEvent, mode);
                    if (nestedEvent.isCancelled()) held = true;
                    else remaining.add(nested);
                }
                if (held) {
                    event.cancel();
                    if (!remaining.isEmpty() && bundleHandler == mc.getNetworkHandler()) {
                        mc.getPacketApplyBatcher().add(bundleHandler, new BundleS2CPacket(remaining));
                    }
                }
                return;
            }
            if (packet instanceof DisconnectS2CPacket || packet instanceof PlayerRespawnS2CPacket
                    || packet instanceof GameJoinS2CPacket || packet instanceof EnterReconfigurationS2CPacket
                    || !isSameSession()) {
                release(false);
                return;
            }
            if (packet instanceof PlayerPositionLookS2CPacket
                    || packet instanceof HealthUpdateS2CPacket health && health.getHealth() <= 0.0F) {
                release(true);
                return;
            }
            int targetId = frozenTarget.getId();
            if ((packet instanceof EntitiesDestroyS2CPacket destroy && destroy.getEntityIds().contains(targetId))
                    || (packet instanceof EntityStatusS2CPacket status && status.entityId == targetId && status.getStatus() == 3)) {
                release(true);
                return;
            }
            if (shouldPassThrough(packet)) return;
            Packet<ClientPlayPacketListener> movement = targetMovementPacket(packet, targetId);
            if (delayedPackets.size() >= MAX_DELAYED_PACKETS || System.nanoTime() - startedAt >= MAX_FREEZE_NANOS) {
                release(true);
                return;
            }
            if (movement != null) updateServerState(movement);
            delayedPackets.addLast(packet);
            event.cancel();
            if (movement != null && hasReachedReleaseOffset(mode)) release(true);
        }
    }

    private boolean hasReachedReleaseOffset(Mode mode) {
        return mode == Mode.AURA
                && serverState.position().squaredDistanceTo(frozenTarget.getEntityPos()) >= AURA_RELEASE_OFFSET_SQUARED;
    }

    private boolean shouldPassThrough(Packet<?> packet) {
        return packet instanceof KeepAliveS2CPacket || packet instanceof CustomPayloadS2CPacket
                || packet instanceof ChatMessageS2CPacket || packet instanceof GameMessageS2CPacket
                || packet instanceof ProfilelessChatMessageS2CPacket || packet instanceof PlaySoundS2CPacket
                || packet instanceof PlaySoundFromEntityS2CPacket || packet instanceof ParticleS2CPacket
                || packet instanceof HealthUpdateS2CPacket || packet instanceof EntityTrackerUpdateS2CPacket
                || packet instanceof EntityAnimationS2CPacket animation && animation.getAnimationId() != 2;
    }

    private Packet<ClientPlayPacketListener> targetMovementPacket(Packet<?> packet, int targetId) {
        if (packet instanceof EntityS2CPacket movement && ((EntityS2CPacketAccessor) movement).entityId() == targetId) return movement;
        if (packet instanceof EntityPositionS2CPacket teleport && teleport.entityId() == targetId) return teleport;
        if (packet instanceof EntityPositionSyncS2CPacket sync && sync.id() == targetId) return sync;
        if (packet instanceof EntityVelocityUpdateS2CPacket velocity && velocity.getEntityId() == targetId) return velocity;
        return null;
    }

    private void updateServerState(Packet<ClientPlayPacketListener> packet) {
        if (packet instanceof EntityS2CPacket movement) {
            Vec3d position = serverState.position();
            if (movement.isPositionChanged()) {
                position = serverTracker.withDelta(movement.getDeltaX(), movement.getDeltaY(), movement.getDeltaZ());
                serverTracker.setPos(position);
            }
            serverState = new EntityPosition(position, serverState.deltaMovement(),
                    movement.hasRotation() ? movement.getYaw() : serverState.yaw(),
                    movement.hasRotation() ? movement.getPitch() : serverState.pitch());
        } else if (packet instanceof EntityPositionS2CPacket teleport) {
            serverState = EntityPosition.apply(serverState, teleport.change(), teleport.relatives());
            serverTracker.setPos(serverState.position());
        } else if (packet instanceof EntityPositionSyncS2CPacket sync) {
            serverState = sync.values();
            serverTracker.setPos(serverState.position());
        } else if (packet instanceof EntityVelocityUpdateS2CPacket velocity) {
            serverState = new EntityPosition(serverState.position(), velocity.getVelocity(),
                    serverState.yaw(), serverState.pitch());
        }
    }

    void release(boolean replay) {
        synchronized (lock) {
            if (frozenTarget == null) return;
            if (replay && isSameSession() && handler.getConnection().isOpen()) {
                Packet<?> packet;
                while ((packet = delayedPackets.pollFirst()) != null) {
                    replayPacket(packet);
                }
            }
            delayedPackets.clear();
            frozenTarget = null;
            world = null;
            player = null;
            handler = null;
            serverState = null;
            serverTracker = null;
            startedAt = 0L;
            resumeAt = System.nanoTime() + RESUME_DELAY_NANOS;
        }
    }

    private boolean isSameSession() {
        return world == mc.world && player == mc.player
                && handler == mc.getNetworkHandler();
    }

    @SuppressWarnings("unchecked")
    private void replayPacket(Packet<?> packet) {
        mc.getPacketApplyBatcher().add(handler, (Packet<ClientPlayPacketListener>) packet);
    }

    void render() {
        Box box;
        synchronized (lock) {
            if (frozenTarget == null || serverState == null
                    || !isSameSession() || !frozenTarget.isAlive()
                    || frozenTarget.isRemoved()) return;
            box = frozenTarget.getBoundingBox().offset(
                    serverState.position().subtract(frozenTarget.getEntityPos()));
        }
        int color = ColorUtil.getClientColor();
        Render3DUtil.drawBox(box, ColorUtil.multAlpha(color, 0.14F / 0.3F), 2.0F, false, true, false);
        Render3DUtil.drawBox(box, ColorUtil.multAlpha(color, 0.9F), 2.0F, true, false, false);
    }
}
