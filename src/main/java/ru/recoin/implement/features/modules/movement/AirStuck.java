package ru.recoin.implement.features.modules.movement;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EntityPosition;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.entity.Entity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.util.PlayerInput;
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
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.GlobalTickEvent;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.implement.events.player.PlayerTickEndEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.player.GodMode;
import ru.recoin.mixins.ClientPlayerEntityRotationAccessor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class AirStuck extends Module {
    private static final long SPOOKY_FREEZE_NANOS = 4_000_000_000L;

    private final SelectSetting modeSetting = new SelectSetting("Mode", "")
            .value("Normal", "Universal", "SpookyTime Old", "HolyTime/BigCraft", "SpookyTime Test", "SpookyTime");

    private final SelectSetting rakejTestMode = new SelectSetting("Режим SpookyTime", "Постоянное зависание или сброс через 4.1 секунды")
            .value("Обычный", "Полубесконечный").selected("Обычный")
            .visible(() -> modeSetting.isSelected("SpookyTime"));

    private final BooleanSetting cancelPackets = new BooleanSetting("Cancel Packets", "Cancel movement packets completely")
            .setValue(true).visible(() -> modeSetting.isSelected("Normal"));

    private final BooleanSetting fallCheck = new BooleanSetting("Fall Check", "Requires player to be in air")
            .setValue(true).visible(() -> modeSetting.isSelected("Universal"));

    private final BooleanSetting groundStop = new BooleanSetting("Ground Stop", "Keep falling and freeze only near the ground")
            .setValue(false);

    private final ValueSetting groundDistance = new ValueSetting("Ground Distance", "Height above the ground to freeze at")
            .setValue(0.5F).range(0.1F, 3.0F)
            .visible(groundStop::isValue);

    private final BooleanSetting waitWithMace = new BooleanSetting("Ждать с булавой", "Зависать с булавой перед касанием земли")
            .setValue(true).visible(() -> isSpookyMode() || isRakejTestMode());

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

    // SpookyTime state
    private transient ClientPlayerEntity testReleasePlayer;
    private transient ClientWorld testReleaseWorld;
    private transient int testReleaseStartAge;
    private transient boolean testReleasePositionSent;
    private transient boolean testReleaseTickEndSeen;
    private transient boolean testReleaseSuppressInput;
    private transient boolean testReleaseQueueFlushing;
    private transient boolean testSendingReleaseInput;
    private final transient ArrayDeque<Packet<?>> testReleaseQueue = new ArrayDeque<>();
    private transient boolean testSavedOnGround;
    private transient boolean testSavedNoClip;
    private transient ClientPlayerEntity testSnapshotPlayer;
    private transient Vec3d testSnapshotPos = Vec3d.ZERO;
    private transient Vec3d testSnapshotVelocity = Vec3d.ZERO;
    private transient boolean testSnapshotValid;
    private transient boolean testSnapshotOnGround;
    private transient double testSnapshotFallDistance;
    private transient boolean testSendingInternal;
    private transient boolean testSuspendedForCorrection;
    private transient volatile PlayerInput testLastSentInput = PlayerInput.DEFAULT;
    private transient volatile boolean testLastSentSprint;
    private transient volatile boolean testInputSentThisTick;
    private transient volatile float testLastSentLookYaw = Float.NaN;
    private transient volatile float testLastSentLookPitch = Float.NaN;
    private transient volatile boolean testHasLastSentLook;

    private static final long RK_RELEASE_NANOS = 4_100_000_000L;
    private transient ClientPlayerEntity rkPlayer;
    private transient ClientWorld rkWorld;
    private transient Vec3d rkAnchor, rkResume, rkVelocity;
    private transient double rkFall;
    private transient boolean rkGround, rkFrozen, rkRefreeze, rkOriginalNoClip, rkSurface;
    private transient boolean rkAttackInProgress, rkReleased, rkReleaseSent;
    private transient long rkReleaseAt;
    private transient long rkSneakUntil, rkServerTick, rkStoppedInputTick;
    private transient boolean rkInputStopped, rkServerSprint, rkInteractionPending;
    private transient PlayerInput rkLastInput;
    private transient PlayerInputC2SPacket rkAuthorizedInput;
    private transient float rkAttackYaw = Float.NaN;
    private transient float rkAttackPitch = Float.NaN;
    private transient PlayerMoveC2SPacket rkAttackLookPacket;

    public static AirStuck getInstance() {
        return ru.recoin.common.util.other.Instance.get(AirStuck.class);
    }

    public boolean isFrozen() {
        return isState() && (isRakejTestMode() ? rkFrozen : frozen);
    }

    public boolean isSpookyFrozen() {
        return isFrozen() && isSpookyMode();
    }

    public boolean isFullMaceCooldownRequired() {
        return fullMaceCooldown.isValue();
    }

    public boolean isOldPositionActive() {
        return isState() && oldPosition.isValue()
                && (isRakejTestMode() ? (rkFrozen || rkReleased) : (frozen || spookyReleased));
    }

    public AirStuck() {
        super("AirStuck", "Air Stuck", ModuleCategory.MOVEMENT);
        setup(modeSetting, rakejTestMode, cancelPackets, fallCheck, groundStop, groundDistance, waitWithMace,
                fullMaceCooldown, improveCriticals, oldPosition);
    }

    @EventHandler(Priority.HIGHEST)
    public void onTick(TickEvent event) {
        if (!isState() || mc.player == null) {
            deactivateRakejTest(true);
            return;
        }
        if (isRakejTestMode()) {
            tickRakejTest(rakejTestMode.isSelected("Полубесконечный"));
            return;
        }
        deactivateRakejTest(false);
        updateFreezeState();
        preserveFallDistance();
    }

    @EventHandler
    public void onGlobalTick(GlobalTickEvent event) {
        onRakejContextClear();
    }

    @EventHandler(Priority.HIGHEST)
    public void onPostMotion(PostMotionEvent event) {
        if (isRakejTestActive()) {
            finishRakejMotion();
            return;
        }
        finishSpookyRelease();
    }

    @EventHandler(Priority.HIGHEST)
    public void onPlayerTickEnd(PlayerTickEndEvent event) {
        if (!isRakejTestMode()) finishSpookyRelease();
    }

    @EventHandler(Priority.LOWEST)
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (event.getType() == EventType.PRE && !isRakejTestMode()) {
            preserveFallDistance();
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        deactivateRakejTest(true);
        resetTestFreezeState();
        clearTestReleaseWindow();
        testLastSentInput = PlayerInput.DEFAULT;
        testLastSentSprint = mc.player != null && mc.player.isSprinting();
        testInputSentThisTick = false;
        testHasLastSentLook = false;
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
        if (mc.player == null || mc.world == null) {
            if (isNewSpookyMode()) resetTestFreezeState();
            return;
        }
        if (isRakejTestMode()) {
            moveRakejTest(event);
            return;
        }
        if (isNewSpookyMode()) {
            handleTestMove(event);
            return;
        }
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
        if (isNewSpookyMode()) return;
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
        } else if (frozen && modeSetting.isSelected("SpookyTime Old")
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
        if (!modeSetting.isSelected("SpookyTime Old") || mc.player == null || mc.player != freezePlayer
                || mc.world != freezeWorld || !mc.player.isAlive() || mc.player.isOnGround()) return;
        beginFreeze(mc.player.getEntityPos());
        mc.player.setVelocity(Vec3d.ZERO);
    }

    private boolean isRakejTestMode() {
        return modeSetting.isSelected("SpookyTime");
    }

    public boolean isRakejTestActive() {
        return isState() && isRakejTestMode();
    }

    private boolean isNewSpookyMode() {
        return modeSetting.isSelected("SpookyTime Test");
    }

    private boolean isSpookyMode() {
        return modeSetting.isSelected("SpookyTime Old") || modeSetting.isSelected("HolyTime/BigCraft");
    }

    private boolean shouldWaitWithMace() {
        return (isSpookyMode() || isRakejTestMode()) && waitWithMace.isValue()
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
            if (isState() && isRakejTestMode()
                    && (event.getPacket() instanceof PlayerRespawnS2CPacket
                    || event.getPacket() instanceof GameJoinS2CPacket)) {
                mc.execute(() -> {
                    deactivateRakejTest(true);
                    setState(false);
                });
                return;
            }
            if (isState() && isNewSpookyMode()
                    && (event.getPacket() instanceof PlayerRespawnS2CPacket
                    || event.getPacket() instanceof GameJoinS2CPacket)) {
                resetTestFreezeState();
                setState(false);
                return;
            }
            if (!event.isCancelled() && isSpookyFrozen() && mc.player == freezePlayer && mc.world == freezeWorld
                    && event.getPacket() instanceof PlayerPositionLookS2CPacket correction) {
                EntityPosition current = new EntityPosition(mc.player.getEntityPos(), mc.player.getVelocity(),
                        mc.player.getYaw(), mc.player.getPitch());
                spookyCorrectionPosition = EntityPosition.apply(current, correction.change(), correction.relatives()).position();
            }
            return;
        }
        if (!isState() || mc.player == null) return;

        if (isRakejTestMode()) {
            filterRakejPacket(event);
            return;
        }

        if (isNewSpookyMode()) {
            if (isTestPlayerValid() && frozen && !testSendingInternal && event.isSend()) {
                Packet<?> packet = event.getPacket();
                if (packet instanceof PlayerMoveC2SPacket || packet instanceof PlayerInputC2SPacket) {
                    event.cancel();
                } else if (packet instanceof ClientCommandC2SPacket command
                        && command.getMode() == ClientCommandC2SPacket.Mode.START_SPRINTING) {
                    event.cancel();
                    stopSpookySprint();
                } else if (!event.isCancelled() && packet instanceof PlayerInteractEntityC2SPacket) {
                    sendTestAttackLook();
                }
            }
            return;
        }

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
        clearTestReleaseWindow();
        resetTestFreezeState();
        resetAttackLook();
        frozen = false;
        spookyCorrectionPosition = null;
        freezeStartedAt = 0L;
        spookyReleased = false;

        if (isRakejTestMode()) {
            GodMode godMode = ru.recoin.common.util.other.Instance.get(GodMode.class);
            if (godMode != null && godMode.isState()) godMode.setState(false);
            activateRakejTest();
            return;
        }

        if (isNewSpookyMode()) {
            return;
        }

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
        deactivateRakejTest(false);

        if (isNewSpookyMode()) {
            if (isTestPlayerValid() && frozen) {
                restoreTestSavedState();
                mc.player.noClip = testSavedNoClip;
                frozen = false;
                syncTestClientPlayerOnRelease();
                testReleasePlayer = mc.player;
                testReleaseWorld = mc.world;
                testReleaseStartAge = mc.player.age;
                testReleasePositionSent = false;
                testReleaseTickEndSeen = false;
                testReleaseQueueFlushing = false;
                testReleaseSuppressInput = true;
                testReleaseQueue.clear();
            }
            resetTestFreezeState();
            return;
        }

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

    // SpookyTime movement and packet synchronization

    private boolean isTestPlayerValid() {
        return mc.player != null && mc.world != null && mc.player == freezePlayer;
    }

    private boolean isTestReleaseWindowActive() {
        return mc.player != null
                && mc.player == testReleasePlayer
                && mc.world == testReleaseWorld
                && mc.player.isAlive()
                && mc.player.age - testReleaseStartAge >= 0
                && mc.player.age - testReleaseStartAge < 6;
    }

    public boolean isTestReleaseAttackBlocked() {
        return mc.player != null
                && mc.player == testReleasePlayer
                && mc.world == testReleaseWorld
                && mc.player.age - testReleaseStartAge >= 0
                && mc.player.age - testReleaseStartAge < 3;
    }

    private void clearTestReleaseWindow() {
        testReleasePlayer = null;
        testReleaseWorld = null;
        testReleasePositionSent = false;
        testReleaseTickEndSeen = false;
        testReleaseSuppressInput = false;
        testReleaseQueueFlushing = false;
        testSendingReleaseInput = false;
        testReleaseQueue.clear();
    }

    private void resetTestFreezeState() {
        if (freezePlayer instanceof ClientPlayerEntity player && frozen) {
            player.noClip = testSavedNoClip;
        }
        freezePlayer = null;
        freezeWorld = null;
        frozen = false;
        testSendingInternal = false;
        testSuspendedForCorrection = false;
        testSnapshotValid = false;
        testSnapshotPlayer = null;
    }

    private void beginTestFreeze() {
        freezePlayer = mc.player;
        freezeWorld = mc.world;
        freezePosition = mc.player.getEntityPos();
        boolean useSnapshot = testSnapshotValid && testSnapshotPlayer == mc.player && testSnapshotPos.equals(freezePosition);
        savedVelocity = useSnapshot ? testSnapshotVelocity : mc.player.getVelocity();
        testSavedOnGround = useSnapshot ? testSnapshotOnGround : mc.player.isOnGround();
        savedFallDistance = useSnapshot ? testSnapshotFallDistance : mc.player.fallDistance;
        testSavedNoClip = mc.player.noClip;
        testSnapshotValid = false;
        frozen = true;
        stopSpookySprint();
    }

    public boolean shouldSuppressSprint() {
        return isState() && isNewSpookyMode() && isTestPlayerValid() && frozen;
    }

    private void stopSpookySprint() {
        boolean wasSprinting = mc.player.isSprinting();
        mc.player.setSprinting(false);
        if (wasSprinting || testLastSentSprint || ru.recoin.core.listener.impl.EventListener.serverSprint) {
            sendTestInternal(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
        }
    }

    private void restoreTestSavedState() {
        mc.player.setVelocity(savedVelocity);
        mc.player.setOnGround(testSavedOnGround);
        stopSpookySprint();
        mc.player.fallDistance = savedFallDistance;
    }

    private void applyTestFrozenState() {
        restoreTestSavedState();
        mc.player.setVelocity(Vec3d.ZERO);
    }

    private void syncTestClientPlayerOnRelease() {
        ClientPlayerEntityRotationAccessor accessor = (ClientPlayerEntityRotationAccessor) mc.player;
        accessor.recoin$setLastPlayerInput(testLastSentInput);
        accessor.recoin$setLastSprinting(testLastSentSprint);
        accessor.recoin$setTicksSinceLastPositionPacketSent(20);
    }

    private boolean tryStartTestFreeze(MoveEvent event) {
        double velocityY = mc.player.getVelocity().y;
        double movementY = event.getMovement().y;
        if (mc.player.isOnGround() || (velocityY >= -0.05D && movementY >= -0.05D)) {
            return false;
        }
        Vec3d pos = mc.player.getEntityPos();
        Double groundY = findMaceGroundY();
        if (groundY == null) {
            if (pos.y >= mc.world.getBottomY() + 10) {
                return false;
            }
        } else {
            double feetY = mc.player.getBoundingBox().minY;
            double nextFeetY = feetY + Math.min(velocityY, movementY);
            double stopY = groundY + 0.07D;
            boolean atStop = feetY <= stopY && feetY > groundY + 0.05D;
            boolean crossesStop = nextFeetY <= stopY && feetY > stopY;
            if (!atStop && !crossesStop) {
                return false;
            }
        }
        beginTestFreeze();
        return true;
    }

    private void handleTestMove(MoveEvent event) {
        if (freezePlayer != null && freezePlayer != mc.player) {
            resetTestFreezeState();
        }
        if (testSuspendedForCorrection) {
            return;
        }
        if (!frozen && !tryStartTestFreeze(event)) {
            return;
        }
        event.setMovement(Vec3d.ZERO);
        mc.player.noClip = true;
        mc.player.setPosition(freezePosition.x, freezePosition.y, freezePosition.z);
        applyTestFrozenState();
    }

    private boolean matchesLastSentLook(float yaw, float pitch) {
        return testHasLastSentLook
                && Float.isFinite(yaw)
                && Float.isFinite(pitch)
                && MathHelper.wrapDegrees(yaw - testLastSentLookYaw) == 0.0F
                && pitch == testLastSentLookPitch;
    }

    private void sendTestInternal(Packet<?> packet) {
        if (mc.getNetworkHandler() == null) return;
        testSendingInternal = true;
        try {
            mc.getNetworkHandler().sendPacket(packet);
        } finally {
            testSendingInternal = false;
        }
    }

    private void sendTestAttackLook() {
        if (mc.getNetworkHandler() == null || !isTestPlayerValid() || !frozen) return;
        Angle rotation = RotationController.INSTANCE.getRotation();
        float yaw = rotation.getYaw();
        float pitch = rotation.getPitch();
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) return;
        pitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
        if (matchesLastSentLook(yaw, pitch)) return;
        sendTestInternal(new PlayerMoveC2SPacket.LookAndOnGround(
                yaw, pitch, mc.player.isOnGround(), mc.player.horizontalCollision
        ));
    }

    public void onTestPreTick() {
        flushTestReleaseQueue();
        if (shouldSuppressSprint()) stopSpookySprint();
        testSnapshotValid = false;
        if (isState() && isNewSpookyMode() && mc.player != null && mc.world != null && !frozen) {
            testSnapshotPlayer = mc.player;
            testSnapshotPos = mc.player.getEntityPos();
            testSnapshotVelocity = mc.player.getVelocity();
            testSnapshotOnGround = mc.player.isOnGround();
            testSnapshotFallDistance = mc.player.fallDistance;
            testSnapshotValid = true;
        }
    }

    public void onTestPostPhysics() {
        if (isState() && isNewSpookyMode() && isTestPlayerValid() && frozen && !testSuspendedForCorrection) {
            applyTestFrozenState();
        }
        testSnapshotValid = false;
    }

    public void resyncTestReleaseInput() {
        if (isTestReleaseWindowActive() && !testReleasePositionSent && !testSendingReleaseInput && mc.getNetworkHandler() != null) {
            if (!testInputSentThisTick) {
                testSendingReleaseInput = true;
                try {
                    mc.getNetworkHandler().sendPacket(new PlayerInputC2SPacket(mc.player.input.playerInput));
                } finally {
                    testSendingReleaseInput = false;
                }
            }
            ((ClientPlayerEntityRotationAccessor) mc.player).recoin$setLastPlayerInput(testLastSentInput);
        }
    }

    private void flushTestReleaseQueue() {
        if (!isTestReleaseWindowActive()) {
            clearTestReleaseWindow();
        } else if (testReleasePositionSent && testReleaseTickEndSeen && mc.getNetworkHandler() != null) {
            testReleaseQueueFlushing = true;
            List<Packet<?>> queued = new ArrayList<>(testReleaseQueue);
            testReleaseQueue.clear();
            for (Packet<?> packet : queued) {
                if (!isTestReleaseWindowActive()) {
                    clearTestReleaseWindow();
                    return;
                }
                mc.getNetworkHandler().sendPacket(packet);
            }
        }
    }

    public void onTestInput(InputEvent event) {
        if (isState() && isNewSpookyMode() && isTestPlayerValid() && frozen && !testSuspendedForCorrection) {
            stopSpookySprint();
            event.inputNone();
            event.setServerRelative(true);
            return;
        }
        if (isTestReleaseWindowActive() && testReleaseSuppressInput && !testReleasePositionSent) {
            event.inputNone();
            event.setServerRelative(true);
            if (mc.player != null) {
                mc.player.setSprinting(false);
            }
        }
    }

    public boolean onTestReleaseOutgoing(Packet<?> packet) {
        if (!isTestReleaseWindowActive()) {
            clearTestReleaseWindow();
            return false;
        }
        if (packet instanceof PlayerMoveC2SPacket move
                && move.changesLook()
                && matchesLastSentLook(move.getYaw(mc.player.getYaw()), move.getPitch(mc.player.getPitch()))) {
            Packet<?> stripped = move.changesPosition()
                    ? new PlayerMoveC2SPacket.PositionAndOnGround(
                            move.getX(mc.player.getX()),
                            move.getY(mc.player.getY()),
                            move.getZ(mc.player.getZ()),
                            move.isOnGround(),
                            move.horizontalCollision()
                    )
                    : new PlayerMoveC2SPacket.OnGroundOnly(move.isOnGround(), move.horizontalCollision());
            if (mc.getNetworkHandler() != null) {
                mc.getNetworkHandler().sendPacket(stripped);
            }
            return true;
        }
        if (!testReleasePositionSent && !testSendingReleaseInput && packet instanceof PlayerInputC2SPacket) {
            return true;
        }
        if (packet instanceof PlayerInteractEntityC2SPacket || packet instanceof HandSwingC2SPacket) {
            return isTestReleaseAttackBlocked();
        }
        if (testReleaseQueueFlushing) {
            return false;
        }
        if (packet instanceof PlayerActionC2SPacket
                || packet instanceof PlayerInteractItemC2SPacket
                || packet instanceof PlayerInteractBlockC2SPacket
                || packet instanceof UpdateSelectedSlotC2SPacket) {
            if (testReleaseQueue.size() < 64) {
                testReleaseQueue.addLast(packet);
            }
            return true;
        }
        return false;
    }

    public void onTestPacketAccepted(Packet<?> packet) {
        if (packet instanceof ClientTickEndC2SPacket) {
            testInputSentThisTick = false;
        } else if (packet instanceof PlayerInputC2SPacket inputPacket) {
            testLastSentInput = inputPacket.input();
            testInputSentThisTick = true;
        } else if (packet instanceof ClientCommandC2SPacket command) {
            if (command.getMode() == ClientCommandC2SPacket.Mode.START_SPRINTING) {
                testLastSentSprint = true;
            } else if (command.getMode() == ClientCommandC2SPacket.Mode.STOP_SPRINTING) {
                testLastSentSprint = false;
            }
        } else if (packet instanceof PlayerMoveC2SPacket move && move.changesLook()) {
            testLastSentLookYaw = move.getYaw(testLastSentLookYaw);
            testLastSentLookPitch = move.getPitch(testLastSentLookPitch);
            testHasLastSentLook = Float.isFinite(testLastSentLookYaw) && Float.isFinite(testLastSentLookPitch);
        }

        if (isTestReleaseWindowActive()) {
            if (packet instanceof PlayerMoveC2SPacket move && move.changesPosition()) {
                testReleasePositionSent = true;
                testReleaseSuppressInput = false;
            } else if (packet instanceof ClientTickEndC2SPacket && testReleasePositionSent) {
                testReleaseTickEndSeen = true;
            }
        }
    }

    public void onTestServerPacket(Packet<?> packet) {
        if (packet instanceof PlayerPositionLookS2CPacket
                || packet instanceof GameJoinS2CPacket
                || packet instanceof PlayerRespawnS2CPacket) {
            testHasLastSentLook = false;
        }
        if (packet instanceof GameJoinS2CPacket || packet instanceof PlayerRespawnS2CPacket) {
            testLastSentInput = PlayerInput.DEFAULT;
            testLastSentSprint = false;
            testInputSentThisTick = false;
        }
    }

    public void onTestVelocityUpdate() {
        if (!isState() || !isNewSpookyMode() || mc.player == null) return;
        Vec3d velocity = mc.player.getVelocity();
        if (testSnapshotValid && testSnapshotPlayer == mc.player) {
            testSnapshotVelocity = velocity;
        }
        if (isTestPlayerValid() && frozen) {
            savedVelocity = velocity;
            mc.player.setVelocity(velocity);
        }
    }

    public void onTestPositionCorrection(boolean after) {
        if (!isState() || !isNewSpookyMode() || !isTestPlayerValid()) return;
        if (!after) {
            testSuspendedForCorrection = frozen;
            if (frozen) {
                mc.player.noClip = testSavedNoClip;
            }
            frozen = false;
            testSnapshotValid = false;
        } else if (testSuspendedForCorrection) {
            beginTestFreeze();
            testSuspendedForCorrection = false;
        }
    }

    // Mode "SpookyTime" (freeze on fall with 4.1s optional release & silent attack look)

    public record FrozenMotion(boolean onGround, double fallDistance, double velocityY) {}

    public boolean isRakejTestSneakBlocked() {
        return System.currentTimeMillis() < rkSneakUntil;
    }

    public void onRakejTestInteraction() {
        if (isRakejTestActive()) rkInteractionPending = true;
    }

    public boolean prepareRakejTestInventoryAction() {
        return !isRakejTestActive() || prepareRakejInventoryAction();
    }

    public boolean isRakejTestAttackReady() {
        return !isRakejTestActive() || (validRakejContext() && !rkReleased);
    }

    public FrozenMotion getRakejTestMotion() {
        return isRakejTestActive() && improveCriticals.isValue() && validRakejContext() && rkFrozen
                ? new FrozenMotion(rkGround, rkFall, rkVelocity.y) : null;
    }

    public boolean beginRakejTestAttack(Angle angle) {
        if (!isRakejTestActive()) return true;
        if (!validRakejContext() || rkReleased || angle == null
                || !Float.isFinite(angle.getYaw()) || !Float.isFinite(angle.getPitch())) {
            return false;
        }
        rkAttackInProgress = true;
        return true;
    }

    public boolean isRakejTestAttackInProgress() {
        return isRakejTestActive() && rkAttackInProgress;
    }

    public void endRakejTestAttack() {
        rkAttackInProgress = false;
    }

    public void beforeRakejTestCorrection() {
        if (!isRakejTestActive() || !validRakejContext()) return;
        rkRefreeze = rkFrozen || rkReleased;
        rkReleased = rkReleaseSent = false;
        rkFrozen = false;
        rkPlayer.noClip = rkOriginalNoClip;
    }

    public void afterRakejTestCorrection() {
        if (!isRakejTestActive() || !validRakejContext()) return;
        rkAnchor = rkPlayer.getEntityPos();
        captureRakejTest();
        resetRakejAttackLook();
        if (rkRefreeze) {
            rkSurface = rkGround;
            rkFrozen = true;
            pinRakejTest();
        }
        rkRefreeze = false;
        rkReleaseAt = System.nanoTime() + RK_RELEASE_NANOS;
    }

    public void afterRakejTestVelocity() {
        if (!isRakejTestActive() || !validRakejContext() || !rkFrozen) return;
        Vec3d received = rkPlayer.getVelocity();
        if (received.y != 0.0D && Math.abs(received.y) <= 0.0030001D) {
            rkPlayer.setVelocity(received.x, 0.0D, received.z);
        }
        if (!rkAuraActive()) rkVelocity = rkPlayer.getVelocity();
    }

    public void onRakejTestPacketSent(Packet<?> packet) {
        if (!isRakejTestActive() || !validRakejContext()) return;
        if (rkReleased && packet instanceof PlayerMoveC2SPacket movement && movement.changesPosition()) {
            rkReleaseSent = true;
        }
        if (packet instanceof ClientTickEndC2SPacket) rkServerTick++;
        if (packet instanceof PlayerMoveC2SPacket || packet instanceof ClientTickEndC2SPacket) {
            rkInteractionPending = false;
        }
        if (packet instanceof PlayerInputC2SPacket input) rkLastInput = input.input();
        if (packet instanceof ClientCommandC2SPacket command) {
            if (command.getMode() == ClientCommandC2SPacket.Mode.START_SPRINTING) rkServerSprint = true;
            if (command.getMode() == ClientCommandC2SPacket.Mode.STOP_SPRINTING) rkServerSprint = false;
        }
    }

    public void onRakejContextClear() {
        if (mc.player == null || mc.world == null) deactivateRakejTest(true);
    }

    private boolean validRakejContext() {
        return rkPlayer != null && rkPlayer == mc.player && rkWorld == mc.world;
    }

    private boolean rkAuraActive() {
        Aura aura = Aura.getInstance();
        return aura != null && aura.isState();
    }

    private void resetRakejAttackLook() {
        rkAttackYaw = rkAttackPitch = Float.NaN;
        rkAttackLookPacket = null;
    }

    private void sendRakejAttackLook() {
        if (mc.getNetworkHandler() == null || !validRakejContext() || !rkFrozen) return;
        Angle rotation = RotationController.INSTANCE.getRotation();
        float yaw = rotation.getYaw();
        float pitch = rotation.getPitch();
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) return;
        pitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
        if (yaw == rkAttackYaw && pitch == rkAttackPitch) return;
        rkAttackLookPacket = new PlayerMoveC2SPacket.LookAndOnGround(
                yaw, pitch, mc.player.isOnGround(), mc.player.horizontalCollision
        );
        try {
            mc.getNetworkHandler().sendPacket(rkAttackLookPacket);
            rkAttackYaw = yaw;
            rkAttackPitch = pitch;
        } finally {
            rkAttackLookPacket = null;
        }
    }

    private void activateRakejTest() {
        if (mc.player == null || mc.world == null) return;
        rkPlayer = mc.player;
        rkWorld = mc.world;
        rkOriginalNoClip = rkPlayer.noClip;
        rkServerSprint = ru.recoin.core.listener.impl.EventListener.serverSprint;
        resetRakejAttackLook();
        captureRakejTest();
    }

    private void captureRakejTest() {
        rkResume = rkPlayer.getEntityPos();
        rkVelocity = rkPlayer.getVelocity();
        rkGround = rkPlayer.isOnGround();
        rkFall = rkPlayer.fallDistance;
    }

    private void tickRakejTest(boolean semiInfinite) {
        if (rkPlayer == null) {
            activateRakejTest();
            return;
        }
        if (!validRakejContext()) {
            deactivateRakejTest(true);
            return;
        }
        long now = System.nanoTime();
        if (rkReleased) {
            finishRakejRelease();
        } else if (rkSurface || !semiInfinite) {
            rkReleaseAt = now + RK_RELEASE_NANOS;
        } else if (rkFrozen && now >= rkReleaseAt) {
            rkFrozen = false;
            rkReleased = true;
            rkReleaseSent = false;
            rkPlayer.noClip = rkOriginalNoClip;
            restoreRakejTest();
        }
        if (rkFrozen) {
            rkSneakUntil = System.currentTimeMillis() + 500L;
            pinRakejTest();
        } else {
            captureRakejTest();
        }
    }

    private void finishRakejMotion() {
        if (validRakejContext() && rkReleased && rkReleaseSent) {
            finishRakejRelease();
            pinRakejTest();
        }
    }

    private void finishRakejRelease() {
        captureRakejTest();
        rkAnchor = rkPlayer.getEntityPos();
        rkReleased = rkReleaseSent = false;
        rkFrozen = true;
        rkReleaseAt = System.nanoTime() + RK_RELEASE_NANOS;
        resetRakejAttackLook();
    }

    private void moveRakejTest(MoveEvent event) {
        if (rkPlayer == null) activateRakejTest();
        if (!validRakejContext()) return;
        if (rkReleased) {
            if (shouldWaitWithMace()) {
                Vec3d stop = maceWaitPosition(event.getMovement());
                if (stop != null) {
                    Vec3d movement = event.getMovement();
                    event.setMovement(new Vec3d(movement.x, stop.y - mc.player.getY(), movement.z));
                }
            }
            return;
        }
        if (!rkFrozen) {
            Vec3d targetPos = null;
            if (shouldWaitWithMace()) {
                targetPos = maceWaitPosition(event.getMovement());
            } else if (groundStop.isValue()) {
                if (shouldRakejGroundStop(event.getMovement())) {
                    targetPos = rkPlayer.getEntityPos();
                }
            } else {
                boolean falling = rkPlayer.getVelocity().y < -0.05D || event.getMovement().y < -0.05D;
                if (falling && !rkPlayer.isOnGround() && rkPlayer.fallDistance > 0.0D) {
                    targetPos = rkPlayer.getEntityPos();
                }
            }
            if (targetPos == null) return;
            captureRakejTest();
            rkAnchor = targetPos;
            rkSurface = rkGround;
            rkFrozen = true;
            rkReleaseAt = System.nanoTime() + RK_RELEASE_NANOS;
            rkSneakUntil = System.currentTimeMillis() + 500L;
            resetRakejAttackLook();
        }
        pinRakejTest();
        event.setMovement(Vec3d.ZERO);
    }

    private boolean shouldRakejGroundStop(Vec3d movement) {
        double stopHeight = groundDistance.getValue();
        double groundHeight = getGroundHeight(stopHeight + Math.max(0.0D, -movement.y) + 0.1D);
        return groundHeight <= stopHeight || (movement.y < 0.0D && groundHeight + movement.y <= stopHeight);
    }

    private void filterRakejPacket(PacketEvent event) {
        if (!validRakejContext() || !event.isSend()) return;
        Packet<?> packet = event.getPacket();
        if (packet == rkAttackLookPacket) return;
        if (!event.isCancelled() && rkFrozen && packet instanceof PlayerInteractEntityC2SPacket) {
            sendRakejAttackLook();
        }
        boolean inputAllowed = !(packet instanceof PlayerInputC2SPacket)
                || packet == rkAuthorizedInput || rkAuraActive() && !rkSurface || !rkFrozen;
        boolean movementAllowed = !(packet instanceof PlayerMoveC2SPacket) || !rkFrozen;
        if (!inputAllowed || !movementAllowed) event.cancel();
    }

    private void pinRakejTest() {
        rkPlayer.noClip = true;
        rkPlayer.setPosition(rkAnchor.x, rkAnchor.y, rkAnchor.z);
        rkPlayer.setVelocity(Vec3d.ZERO);
        if (improveCriticals.isValue() && (!rkAuraActive() || rkSurface)) {
            rkPlayer.setOnGround(rkGround);
            rkPlayer.fallDistance = rkFall;
        }
    }

    private void restoreRakejTest() {
        if (rkResume != null) rkPlayer.setPosition(rkResume.x, rkResume.y, rkResume.z);
        rkPlayer.setVelocity(rkVelocity);
        rkPlayer.setOnGround(rkGround);
        rkPlayer.fallDistance = rkFall;
        if (mc.getNetworkHandler() != null && rkPlayer.input != null) {
            mc.getNetworkHandler().sendPacket(new PlayerInputC2SPacket(rkPlayer.input.playerInput));
        }
    }

    private void deactivateRakejTest(boolean worldChange) {
        if (validRakejContext()) {
            boolean wasFrozen = rkFrozen;
            rkFrozen = false;
            if (wasFrozen) {
                rkSneakUntil = System.currentTimeMillis() + 500L;
                rkPlayer.noClip = rkOriginalNoClip;
                if (!worldChange) restoreRakejTest();
            }
        } else if (rkPlayer != null && rkFrozen) {
            rkPlayer.noClip = rkOriginalNoClip;
        }
        rkPlayer = null;
        rkWorld = null;
        rkAnchor = rkResume = rkVelocity = null;
        rkFrozen = rkRefreeze = rkSurface = rkReleased = rkReleaseSent = false;
        rkReleaseAt = 0L;
        rkLastInput = null;
        rkAuthorizedInput = null;
        rkAttackInProgress = rkInputStopped = rkServerSprint = rkInteractionPending = false;
        rkServerTick = rkStoppedInputTick = 0L;
        resetRakejAttackLook();
    }

    private boolean prepareRakejInventoryAction() {
        if (!rkFrozen) {
            rkInputStopped = false;
            return true;
        }
        if (!validRakejContext() || rkPlayer.input == null || mc.getNetworkHandler() == null) return false;
        PlayerInput input = rkLastInput != null ? rkLastInput : rkPlayer.input.playerInput;
        boolean idle = !rkServerSprint && input != null && !input.forward() && !input.backward()
                && !input.left() && !input.right() && !input.jump() && !input.sprint();
        if (!idle) {
            if (rkInteractionPending && (!rkInputStopped || rkServerTick != rkStoppedInputTick)) {
                rkInputStopped = true;
                rkStoppedInputTick = rkServerTick;
                if (rkServerSprint) {
                    mc.getNetworkHandler().sendPacket(new ClientCommandC2SPacket(
                            rkPlayer, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
                }
                rkAuthorizedInput = new PlayerInputC2SPacket(new PlayerInput(
                        false, false, false, false, false, rkPlayer.input.playerInput.sneak(), false));
                try {
                    mc.getNetworkHandler().sendPacket(rkAuthorizedInput);
                } finally {
                    rkAuthorizedInput = null;
                }
            }
            return false;
        }
        return !rkInputStopped || rkServerTick > rkStoppedInputTick;
    }

}
