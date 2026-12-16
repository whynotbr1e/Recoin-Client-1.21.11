package ru.recoin.implement.features.modules.combat;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.EntityPosition;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TrackedPosition;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.common.CommonPingS2CPacket;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.QuickImports;
import ru.recoin.mixins.EntityS2CPacketAccessor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.function.Predicate;

final class FunTimeBackTrackPackets implements QuickImports {
    private final ArrayDeque<Received> queue = new ArrayDeque<>();
    private ClientPlayNetworkHandler handler;
    private LivingEntity target;
    private EntityPosition serverState;
    private TrackedPosition tracker;
    private boolean holding;
    private boolean longHold;
    private boolean flushKnockback;
    private boolean smooth;
    private boolean hasTimeline;
    private long playbackTime;
    private long lastPlaybackUpdate;
    private long playbackStart;
    private Predicate<Vec3d> smoothRange;
    private long cooldownNanos;
    private long recoilNanos;
    private long resumeAt;
    private long recoilAt;
    private int playerId = -1;

    private record Received(Packet<?> packet, long time) {}

    synchronized void update(LivingEntity next, boolean enabled, boolean extended, long delay, long maxHold,
                             long cooldown, long recoil, boolean knockback, Predicate<Vec3d> allowed) {
        if (smooth) reset();
        if (handler != mc.getNetworkHandler() || next != target || !enabled) {
            flush();
            handler = mc.getNetworkHandler();
            target = enabled ? next : null;
            serverState = null;
            tracker = null;
        }
        longHold = extended;
        cooldownNanos = cooldown;
        recoilNanos = recoil;
        flushKnockback = knockback;
        playerId = mc.player != null ? mc.player.getId() : -1;
        if (target == null || handler == null) return;
        if (serverState == null) {
            tracker = new TrackedPosition();
            tracker.setPos(target.getTrackedPosition().getPos());
            serverState = new EntityPosition(tracker.getPos(), target.getVelocity(), target.getYaw(), target.getPitch());
        }
        long now = System.nanoTime();
        holding = now - resumeAt >= 0 && (recoilAt == 0 || now - recoilAt >= recoilNanos)
                && allowed.test(serverState.position());
        if (!holding) {
            flush();
        } else if (extended) {
            if (!queue.isEmpty() && now - queue.peekFirst().time() >= maxHold) flush();
        } else {
            drain(now - delay);
        }
    }

    synchronized void updateSmooth(LivingEntity next, boolean enabled, long delay, Predicate<Vec3d> allowed) {
        if (!smooth) reset();
        if (handler != mc.getNetworkHandler() || next != target || !enabled) {
            reset();
            handler = mc.getNetworkHandler();
            target = enabled ? next : null;
        }
        smooth = true;
        longHold = false;
        smoothRange = allowed;
        flushKnockback = true;
        playerId = mc.player == null ? -1 : mc.player.getId();
        if (target == null || handler == null) return;
        if (serverState == null) {
            tracker = new TrackedPosition();
            tracker.setPos(target.getTrackedPosition().getPos());
            serverState = new EntityPosition(tracker.getPos(), target.getVelocity(), target.getYaw(), target.getPitch());
        }
        long now = System.nanoTime();
        if (now < resumeAt || !allowed.test(serverState.position())) {
            flush();
            hasTimeline = false;
            return;
        }
        holding = true;
        if (!hasTimeline) {
            playbackTime = lastPlaybackUpdate = playbackStart = now;
            hasTimeline = true;
        }
        long elapsed = Math.max(0, now - lastPlaybackUpdate);
        // Ease into the delay and converge gradually, including when the setting changes.
        long currentDelay = lastPlaybackUpdate - playbackTime;
        long error = delay - currentDelay;
        double ramp = Math.min(1.0, (now - playbackStart) / 150_000_000.0);
        double gain = -Math.expm1(-elapsed / 110_000_000.0);
        long limit = Math.round(elapsed * 0.45 * ramp);
        long adjustment = Math.clamp(Math.round(error * gain), -limit, limit);
        playbackTime = now - currentDelay - adjustment;
        lastPlaybackUpdate = now;
        drain(playbackTime);
    }

    synchronized boolean intercept(Packet<?> packet, PacketListener listener) {
        if (listener != handler || handler == null || handler != mc.getNetworkHandler() || target == null) return false;
        if (smooth && packet instanceof BundleS2CPacket bundle) {
            var passed = new ArrayList<Packet<? super ClientPlayPacketListener>>();
            boolean delayed = false;
            for (var nested : bundle.getPackets()) {
                if (intercept(nested, listener)) delayed = true;
                else passed.add(nested);
            }
            if (delayed && !passed.isEmpty()) mc.getPacketApplyBatcher().add(handler, new BundleS2CPacket(passed));
            return delayed;
        }
        Action action = classify(packet);
        if (action == Action.PASS) return false;
        boolean queued = !queue.isEmpty();
        if (action == Action.FLUSH || action == Action.RECOIL) {
            if (action == Action.RECOIL) recoilAt = System.nanoTime();
            if (smooth) {
                hasTimeline = false;
                resumeAt = System.nanoTime() + 150_000_000L;
            }
            if (queued) {
                queue.addLast(new Received(packet, System.nanoTime()));
                flush();
                return true;
            }
            holding = false;
            return false;
        }
        track(packet);
        if (!holding && !queued) return false;
        if (smooth && smoothRange != null && !smoothRange.test(serverState.position())) {
            queue.addLast(new Received(packet, System.nanoTime()));
            flush();
            hasTimeline = false;
            resumeAt = System.nanoTime() + 150_000_000L;
            return true;
        }
        queue.addLast(new Received(packet, System.nanoTime()));
        if (queue.size() >= (longHold ? 2048 : 220)) {
            recoilAt = System.nanoTime();
            flush();
        }
        return true;
    }

    synchronized Vec3d realPosition() {
        return serverState != null ? serverState.position() : null;
    }

    synchronized boolean hasPackets() {
        return !queue.isEmpty();
    }

    synchronized void reset() {
        flush();
        target = null;
        handler = null;
        serverState = null;
        tracker = null;
        resumeAt = 0;
        recoilAt = 0;
        smooth = false;
        smoothRange = null;
        hasTimeline = false;
        playbackTime = lastPlaybackUpdate = playbackStart = 0;
    }

    private enum Action { PASS, HOLD, FLUSH, RECOIL }

    private Action classify(Packet<?> packet) {
        if (packet instanceof BundleS2CPacket bundle) {
            Action result = Action.PASS;
            for (var nested : bundle.getPackets()) {
                Action next = classify(nested);
                if (next.ordinal() > result.ordinal()) result = next;
            }
            return result;
        }
        if (packet instanceof DisconnectS2CPacket || packet instanceof PlayerRespawnS2CPacket
                || packet instanceof GameJoinS2CPacket || packet instanceof EnterReconfigurationS2CPacket
                || packet instanceof EntitiesDestroyS2CPacket destroyed && destroyed.getEntityIds().contains(target.getId())) {
            return Action.FLUSH;
        }
        if (packet instanceof PlayerPositionLookS2CPacket) return Action.RECOIL;
        if (flushKnockback && (packet instanceof EntityVelocityUpdateS2CPacket velocity
                && velocity.getEntityId() == playerId && velocity.getVelocity().lengthSquared() > 0
                || packet instanceof ExplosionS2CPacket explosion
                && explosion.playerKnockback().filter(v -> v.lengthSquared() > 0).isPresent())) return Action.RECOIL;
        int id = target.getId();
        if (!smooth && packet instanceof CommonPingS2CPacket
                || packet instanceof EntityS2CPacket move && ((EntityS2CPacketAccessor) move).entityId() == id
                || packet instanceof EntityPositionS2CPacket move && move.entityId() == id
                || packet instanceof EntityPositionSyncS2CPacket sync && sync.id() == id
                || packet instanceof EntityVelocityUpdateS2CPacket velocity && velocity.getEntityId() == id) return Action.HOLD;
        return Action.PASS;
    }

    private void track(Packet<?> packet) {
        if (packet instanceof BundleS2CPacket bundle) {
            for (var nested : bundle.getPackets()) track(nested);
        } else if (packet instanceof EntityS2CPacket move && ((EntityS2CPacketAccessor) move).entityId() == target.getId()) {
            Vec3d pos = serverState.position();
            if (move.isPositionChanged()) {
                pos = tracker.withDelta(move.getDeltaX(), move.getDeltaY(), move.getDeltaZ());
                tracker.setPos(pos);
            }
            serverState = new EntityPosition(pos, serverState.deltaMovement(),
                    move.hasRotation() ? move.getYaw() : serverState.yaw(),
                    move.hasRotation() ? move.getPitch() : serverState.pitch());
        } else if (packet instanceof EntityPositionS2CPacket move && move.entityId() == target.getId()) {
            serverState = EntityPosition.apply(serverState, move.change(), move.relatives());
            tracker.setPos(serverState.position());
        } else if (packet instanceof EntityPositionSyncS2CPacket sync && sync.id() == target.getId()) {
            serverState = sync.values();
            tracker.setPos(serverState.position());
        } else if (packet instanceof EntityVelocityUpdateS2CPacket velocity && velocity.getEntityId() == target.getId()) {
            serverState = new EntityPosition(serverState.position(), velocity.getVelocity(), serverState.yaw(), serverState.pitch());
        }
    }

    private void flush() {
        if (!queue.isEmpty() && longHold) resumeAt = System.nanoTime() + cooldownNanos;
        holding = false;
        drain(Long.MAX_VALUE);
    }

    @SuppressWarnings("unchecked")
    private void drain(long cutoff) {
        while (!queue.isEmpty() && queue.peekFirst().time() <= cutoff) {
            Packet<?> packet = queue.removeFirst().packet();
            if (handler == mc.getNetworkHandler() && handler != null && handler.getConnection().isOpen()) {
                mc.getPacketApplyBatcher().add(handler, (Packet<ClientPlayPacketListener>) packet);
            }
        }
    }
}
