package ru.recoin.implement.features.modules.movement;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EntityPosition;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.entity.Entity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Box;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.implement.events.player.PlayerTickEndEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

import java.util.List;

public final class AirStuck extends Module {
    private static final long SPOOKY_FREEZE_NANOS = 4_000_000_000L;

    private final SelectSetting modeSetting = new SelectSetting("Mode", "")
            .value("Normal", "Universal", "SpookyTime", "HolyTime/BigCraft");

    private final BooleanSetting cancelPackets = new BooleanSetting("Cancel Packets", "Cancel movement packets completely")
            .setValue(true).visible(() -> modeSetting.isSelected("Normal"));

    private final BooleanSetting fallCheck = new BooleanSetting("Fall Check", "Requires player to be in air")
            .setValue(true).visible(() -> modeSetting.isSelected("Universal"));

    private final BooleanSetting groundStop = new BooleanSetting("Ground Stop", "Keep falling and freeze only near the ground")
            .setValue(false);

    private final ValueSetting groundDistance = new ValueSetting("Ground Distance", "Height above the ground to freeze at")
            .setValue(0.5F).range(0.1F, 3.0F).visible(groundStop::isValue);

    private final BooleanSetting waitWithMace = new BooleanSetting("Ждать с булавой", "Зависать с булавой перед касанием земли")
            .setValue(true).visible(this::isSpookyMode);

    private final BooleanSetting fullMaceCooldown = new BooleanSetting("Full Mace Cooldown",
            "Wait for full mace attack cooldown while hovering").setValue(false);

    private final BooleanSetting improveCriticals = new BooleanSetting("Улучшить криты", "Сохранять состояние падения во время зависания")
            .setValue(true);

    private final BooleanSetting oldPosition = new BooleanSetting("Старая позиция",
            "Задерживать игровые обновления и бить цель Aura по её старой позиции во время зависания")
            .setValue(false);

    private transient Vec3d savedVelocity = Vec3d.ZERO;
    private transient Vec3d freezePosition = Vec3d.ZERO;
    private transient double savedFallDistance;
    private transient long freezeStartedAt;
    private transient volatile Vec3d spookyCorrectionPosition;
    private transient Entity freezePlayer;
    private transient ClientWorld freezeWorld;
    private transient boolean spookyReleased;
    private transient boolean frozen;
    private transient float attackYaw = Float.NaN;
    private transient float attackPitch = Float.NaN;
    private transient PlayerMoveC2SPacket attackLookPacket;

    public static AirStuck getInstance() {
        return ru.recoin.common.util.other.Instance.get(AirStuck.class);
    }

    public boolean isFrozen() {
        return isState() && frozen;
    }

    public boolean isSpookyFrozen() {
        return isFrozen() && isSpookyMode();
    }

    public boolean isFullMaceCooldownRequired() {
        return fullMaceCooldown.isValue();
    }

    public boolean isOldPositionActive() {
        return isState() && oldPosition.isValue() && (frozen || spookyReleased);
    }

    public AirStuck() {
        super("AirStuck", "Air Stuck", ModuleCategory.MOVEMENT);
        setup(modeSetting, cancelPackets, fallCheck, groundStop, groundDistance, waitWithMace,
                fullMaceCooldown, improveCriticals, oldPosition);
    }

    @EventHandler(Priority.HIGHEST)
    public void onTick(TickEvent event) {
        updateFreezeState();
        preserveFallDistance();
    }

    @EventHandler(Priority.HIGHEST)
    public void onPostMotion(PostMotionEvent event) {
        finishSpookyRelease();
    }

    @EventHandler(Priority.HIGHEST)
    public void onPlayerTickEnd(PlayerTickEndEvent event) {
        finishSpookyRelease();
    }

    @EventHandler(Priority.LOWEST)
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (event.getType() == EventType.PRE) {
            preserveFallDistance();
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        frozen = false;
        spookyCorrectionPosition = null;
        freezeStartedAt = 0L;
        spookyReleased = false;
        savedVelocity = Vec3d.ZERO;
        savedFallDistance = 0.0D;
        freezePlayer = null;
        freezeWorld = null;
        resetAttackLook();
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (spookyReleased) {
            if (shouldWaitWithMace()) {
                Vec3d stop = maceWaitPosition(event.getMovement());
                if (stop != null) {
                    Vec3d movement = event.getMovement();
                    event.setMovement(new Vec3d(movement.x, stop.y - mc.player.getY(), movement.z));
                }
            }
            return;
        }

        if (!frozen && shouldWaitWithMace()) {
            Vec3d stop = maceWaitPosition(event.getMovement());
            if (stop == null) return;
            beginFreeze(stop);
        }

        if (groundStop.isValue() && !frozen) {
            handleGroundStop(event);
            return;
        }

        if (isSpookyMode() && !frozen) {
            boolean falling = mc.player.getVelocity().y < 0.0D && event.getMovement().y < 0.0D;
            boolean nearGround = getGroundHeight(Math.max(0.0D, -event.getMovement().y) + 0.001D)
                    < -event.getMovement().y;
            if (!falling || mc.player.isOnGround() || mc.player.fallDistance <= 0.0D
                    || mc.player.fallDistance < 0.45D && !nearGround) return;
            beginFreeze(mc.player.getEntityPos());
        }

        if (modeSetting.isSelected("Universal")) {
            if (fallCheck.isValue()) {
                if (!frozen && !mc.player.isOnGround() && (mc.player.fallDistance > 0.0F || mc.player.getVelocity().y < 0.0D)) {
                    beginFreeze(mc.player.getEntityPos());
                }
                if (!frozen) return;
            }
            event.setMovement(Vec3d.ZERO);
            mc.player.setVelocity(Vec3d.ZERO);
            preserveFallDistance();
            return;
        }

        if (!frozen) return;
        event.setMovement(Vec3d.ZERO);
        mc.player.setPosition(freezePosition.x, freezePosition.y, freezePosition.z);
        mc.player.setVelocity(Vec3d.ZERO);
        preserveFallDistance();
    }

    private void beginFreeze(Vec3d position) {
        resetAttackLook();
        freezePosition = position;
        savedVelocity = mc.player.getVelocity();
        savedFallDistance = mc.player.fallDistance;
        freezePlayer = mc.player;
        freezeWorld = mc.world;
        freezeStartedAt = System.nanoTime();
        spookyReleased = false;
        spookyCorrectionPosition = null;
        frozen = true;
    }

    private void preserveFallDistance() {
        if (isFrozen() && improveCriticals.isValue() && savedFallDistance > 0.0D
                && mc.player == freezePlayer && mc.world == freezeWorld && !mc.player.isOnGround()) {
            mc.player.fallDistance = Math.max(mc.player.fallDistance, savedFallDistance);
        }
    }

    private void updateFreezeState() {
        if ((frozen || spookyReleased) && (mc.player != freezePlayer || mc.world != freezeWorld
                || mc.player == null || !mc.player.isAlive())) {
            frozen = false;
            spookyCorrectionPosition = null;
            freezeStartedAt = 0L;
            spookyReleased = false;
            return;
        }
        Vec3d correction = spookyCorrectionPosition;
        if (frozen && isSpookyMode() && correction != null) {
            resetAttackLook();
            spookyCorrectionPosition = null;
            freezePosition = correction;
            freezeStartedAt = System.nanoTime();
        }
        if (spookyReleased) {
            finishSpookyRelease();
        } else if (frozen && modeSetting.isSelected("SpookyTime")
                && System.nanoTime() - freezeStartedAt >= SPOOKY_FREEZE_NANOS) {
            mc.player.setVelocity(savedVelocity);
            mc.player.fallDistance = savedFallDistance;
            frozen = false;
            spookyReleased = true;
        }
    }

    private void finishSpookyRelease() {
        if (!spookyReleased) return;
        spookyReleased = false;
        if (!modeSetting.isSelected("SpookyTime") || mc.player == null || mc.player != freezePlayer
                || mc.world != freezeWorld || !mc.player.isAlive() || mc.player.isOnGround()) return;
        beginFreeze(mc.player.getEntityPos());
        mc.player.setVelocity(Vec3d.ZERO);
    }

    private boolean isSpookyMode() {
        return modeSetting.isSelected("SpookyTime") || modeSetting.isSelected("HolyTime/BigCraft");
    }

    private boolean shouldWaitWithMace() {
        return isSpookyMode() && waitWithMace.isValue()
                && (mc.player.getMainHandStack().isOf(Items.MACE) || mc.player.getOffHandStack().isOf(Items.MACE));
    }

    private Vec3d maceWaitPosition(Vec3d movement) {
        double velocityY = mc.player.getVelocity().y;
        if (mc.player.isOnGround() || velocityY >= -0.05D && movement.y >= -0.05D) return null;
        Double groundY = findMaceGroundY();
        if (groundY == null) {
            return mc.player.getY() < mc.world.getBottomY() + 10 ? mc.player.getEntityPos() : null;
        }
        double feetY = mc.player.getBoundingBox().minY;
        double stopY = groundY + 0.07D;
        if (feetY <= stopY && feetY > groundY + 0.05D) return mc.player.getEntityPos();
        if (feetY > stopY && feetY + Math.min(velocityY, movement.y) <= stopY) {
            return new Vec3d(mc.player.getX(), stopY, mc.player.getZ());
        }
        return null;
    }

    private Double findMaceGroundY() {
        Box body = mc.player.getBoundingBox();
        int bottom = Math.max(mc.world.getBottomY(), MathHelper.floor(body.minY) - 64);
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int y = MathHelper.floor(body.minY); y >= bottom; y--) {
            double highest = Double.NEGATIVE_INFINITY;
            for (int x = MathHelper.floor(body.minX); x <= MathHelper.floor(body.maxX); x++) {
                for (int z = MathHelper.floor(body.minZ); z <= MathHelper.floor(body.maxZ); z++) {
                    pos.set(x, y, z);
                    for (Box shape : mc.world.getBlockState(pos).getCollisionShape(mc.world, pos).getBoundingBoxes()) {
                        double top = y + shape.maxY;
                        if (x + shape.maxX > body.minX && x + shape.minX < body.maxX
                                && z + shape.maxZ > body.minZ && z + shape.minZ < body.maxZ
                                && top <= body.minY + 0.05D) highest = Math.max(highest, top);
                    }
                }
            }
            if (highest != Double.NEGATIVE_INFINITY) return highest;
        }
        return null;
    }

    private void resetAttackLook() {
        attackYaw = attackPitch = Float.NaN;
        attackLookPacket = null;
    }

    private void sendSpookyAttackLook() {
        if (mc.getNetworkHandler() == null) return;
        Angle rotation = RotationController.INSTANCE.getRotation();
        float yaw = rotation.getYaw();
        float pitch = rotation.getPitch();
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) return;
        pitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
        if (yaw == attackYaw && pitch == attackPitch) return;
        attackLookPacket = new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch,
                mc.player.isOnGround(), mc.player.horizontalCollision);
        try {
            mc.getNetworkHandler().sendPacket(attackLookPacket);
            attackYaw = yaw;
            attackPitch = pitch;
        } finally {
            attackLookPacket = null;
        }
    }

    @EventHandler(Priority.LOWEST)
    public void onPacket(PacketEvent event) {
        if (event.isReceive()) {
            if (!event.isCancelled() && isSpookyFrozen() && mc.player == freezePlayer && mc.world == freezeWorld
                    && event.getPacket() instanceof PlayerPositionLookS2CPacket correction) {
                EntityPosition current = new EntityPosition(mc.player.getEntityPos(), mc.player.getVelocity(),
                        mc.player.getYaw(), mc.player.getPitch());
                spookyCorrectionPosition = EntityPosition.apply(current, correction.change(), correction.relatives()).position();
            }
            return;
        }
        if (!isState() || mc.player == null) return;

        if (isSpookyFrozen() && !event.isCancelled() && event.isSend()
                && event.getPacket() instanceof PlayerInteractEntityC2SPacket) sendSpookyAttackLook();

        if (modeSetting.isSelected("Universal")) {
            if ((fallCheck.isValue() || groundStop.isValue()) && !frozen) return;
            if (event.isSend() && (event.getPacket() instanceof PlayerMoveC2SPacket
                    || event.getPacket() instanceof PlayerInputC2SPacket
                    || event.getPacket() instanceof ClientTickEndC2SPacket)) {
                event.setCancelled(true);
            }
        } else if (frozen && event.isSend() && event.getPacket() instanceof PlayerMoveC2SPacket packet) {
            if (isSpookyMode() && packet == attackLookPacket) return;
            event.cancel();
            if (modeSetting.isSelected("Normal") && !cancelPackets.isValue()) {
                PlayerIntersectionUtil.sendPacketWithOutEvent(createFrozenPacket(packet));
            }
        }
    }

    @Override
    public void activate() {
        super.activate();
        resetAttackLook();
        frozen = false;
        spookyCorrectionPosition = null;
        freezeStartedAt = 0L;
        spookyReleased = false;

        if (groundStop.isValue()) {
            if (mc.player != null) savedVelocity = mc.player.getVelocity();
            return;
        }

        if (modeSetting.isSelected("Universal")) {
            if (mc.player != null) {
                savedVelocity = mc.player.getVelocity();
                if (!fallCheck.isValue() || (!mc.player.isOnGround() && (mc.player.fallDistance > 0.0F || mc.player.getVelocity().y < 0.0D))) {
                    beginFreeze(mc.player.getEntityPos());
                }
            }
            return;
        }

        if (mc.player != null && modeSetting.isSelected("Normal")) {
            beginFreeze(mc.player.getEntityPos());
        }
    }

    @Override
    public void deactivate() {
        super.deactivate();
        resetAttackLook();

        if ((frozen || spookyReleased) && mc.player != null && mc.player == freezePlayer && mc.world == freezeWorld) {
            mc.player.setVelocity(savedVelocity);
            mc.player.fallDistance = savedFallDistance;
        }

        frozen = false;
        spookyCorrectionPosition = null;
        freezeStartedAt = 0L;
        spookyReleased = false;
    }

    private void handleGroundStop(MoveEvent event) {
        Vec3d movement = event.getMovement();
        double stopHeight = groundDistance.getValue();
        double groundHeight = getGroundHeight(stopHeight + Math.max(0.0D, -movement.y) + 0.1D);

        if (groundHeight <= stopHeight) {
            freeze(event, 0.0D);
        } else if (movement.y < 0.0D && groundHeight + movement.y <= stopHeight) {
            freeze(event, isSpookyMode() ? 0.0D : stopHeight - groundHeight);
        }
    }

    private void freeze(MoveEvent event, double offsetY) {
        event.setMovement(new Vec3d(0.0D, offsetY, 0.0D));
        beginFreeze(mc.player.getEntityPos().add(0.0D, offsetY, 0.0D));
        mc.player.setVelocity(Vec3d.ZERO);
        preserveFallDistance();
    }

    private double getGroundHeight(double range) {
        Vec3d adjusted = Entity.adjustMovementForCollisions(mc.player, new Vec3d(0.0D, -range, 0.0D),
                mc.player.getBoundingBox(), mc.player.getEntityWorld(), List.of());
        return -adjusted.y;
    }

    private PlayerMoveC2SPacket createFrozenPacket(PlayerMoveC2SPacket packet) {
        boolean onGround = packet.isOnGround();
        boolean horizontalCollision = packet.horizontalCollision();

        if (packet.changesPosition() && packet.changesLook()) {
            return new PlayerMoveC2SPacket.Full(
                    freezePosition.x, freezePosition.y, freezePosition.z,
                    packet.getYaw(mc.player.getYaw()), packet.getPitch(mc.player.getPitch()),
                    onGround, horizontalCollision
            );
        }
        if (packet.changesPosition()) {
            return new PlayerMoveC2SPacket.PositionAndOnGround(
                    freezePosition.x, freezePosition.y, freezePosition.z,
                    onGround, horizontalCollision
            );
        }
        if (packet.changesLook()) {
            return new PlayerMoveC2SPacket.LookAndOnGround(
                    packet.getYaw(mc.player.getYaw()), packet.getPitch(mc.player.getPitch()),
                    onGround, horizontalCollision
            );
        }
        return new PlayerMoveC2SPacket.OnGroundOnly(onGround, horizontalCollision);
    }

}
