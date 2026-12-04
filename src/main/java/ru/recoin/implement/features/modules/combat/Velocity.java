package ru.recoin.implement.features.modules.combat;

import com.adl.nativeprotect.Native;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.packet.PacketEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Velocity extends Module {
    SelectSetting mode = new SelectSetting("Mode", "Velocity mode")
            .value("Jump Reset", "Matrix", "Vanilla", "Grim", "Spooky")
            .selected("Jump Reset");
    BooleanSetting correctMovement = new BooleanSetting("Correct Movement",
            "Automatically correct movement direction during knockback")
            .setValue(true)
            .visible(() -> mode.isSelected("Jump Reset"));

    @NonFinal
    boolean velocityFlag;
    @NonFinal
    int correctionCooldown;
    @NonFinal
    Vec3d pendingVelocity;
    @NonFinal
    Vec3d knockbackVelocity = Vec3d.ZERO;
    @NonFinal
    int lastPlayerDamageAge;
    @NonFinal
    int lastVelocityAge = Integer.MIN_VALUE;
    @NonFinal
    volatile int spookyFreeze;
    @NonFinal
    boolean spookyPacketFreeze;
    @NonFinal
    Vec3d spookyFreezePosition = Vec3d.ZERO;

    public static Velocity getInstance() {
        return Instance.get(Velocity.class);
    }

    public Velocity() {
        super("Velocity", "Velocity", ModuleCategory.COMBAT);
        setup(mode, correctMovement);
    }

    @Override
    public void deactivate() {
        clearJumpReset();
        spookyFreeze = 0;
        spookyPacketFreeze = false;
        velocityFlag = false;
        correctionCooldown = 0;
        pendingVelocity = null;
        super.deactivate();
    }

    @Override
    public void activate() {
        velocityFlag = false;
        correctionCooldown = 0;
        pendingVelocity = null;
        clearJumpReset();
        super.activate();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mc.player == null) {
            return;
        }
        if (event.isSend()) {
            handleSpookySend(event);
            return;
        }
        if (event.getType() != PacketEvent.Type.RECEIVE) {
            return;
        }
        if (!mode.isSelected("Jump Reset")
                && (mc.player.isTouchingWater() || mc.player.isSubmergedInWater() || mc.player.isInLava())) {
            return;
        }

        if (mode.isSelected("Jump Reset") && event.getPacket() instanceof EntityDamageS2CPacket damage
                && damage.entityId() == mc.player.getId() && mc.world != null) {
            DamageSource source = damage.createDamageSource(mc.world);
            boolean causedByPlayer = source.getAttacker() instanceof PlayerEntity;
            lastPlayerDamageAge = causedByPlayer ? mc.player.age : Integer.MIN_VALUE;
            if (!causedByPlayer) {
                knockbackVelocity = Vec3d.ZERO;
            }
        }

        if (event.getPacket() instanceof PlayerPositionLookS2CPacket && mode.isSelected("Grim")) {
            correctionCooldown = 5;
        }

        if (!(event.getPacket() instanceof EntityVelocityUpdateS2CPacket packet)
                || packet.getEntityId() != mc.player.getId()) {
            return;
        }

        if (correctionCooldown > 0) {
            correctionCooldown--;
            return;
        }

        switch (mode.getSelected()) {
            case "Vanilla" -> event.cancel();
            case "Matrix" -> {
                event.cancel();
                if (!velocityFlag) {
                    velocityFlag = true;
                } else {
                    velocityFlag = false;
                    Vec3d velocity = packet.getVelocity();
                    pendingVelocity = new Vec3d(-velocity.x * 0.1D, velocity.y, -velocity.z * 0.1D);
                }
            }
            case "Grim" -> {
                event.cancel();
                velocityFlag = true;
            }
            case "Spooky" -> spookyFreeze = 1;
            case "Jump Reset" -> {
                if ((long) mc.player.age - lastPlayerDamageAge > 1) break;
                Vec3d vel = packet.getVelocity();
                knockbackVelocity = new Vec3d(vel.x, 0.0D, vel.z);
                lastVelocityAge = mc.player.age;
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) {
            return;
        }

        if (!mode.isSelected("Jump Reset")) {
            clearJumpReset();
        }

        if (mode.isSelected("Matrix")) {
            handleMatrixTick();
            return;
        }

        if (mode.isSelected("Grim")) {
            handleGrimTick();
            return;
        }

    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player == null || !mode.isSelected("Spooky") || spookyFreeze <= 0) {
            return;
        }
        if (!spookyPacketFreeze) spookyFreezePosition = mc.player.getEntityPos();
        event.setMovement(Vec3d.ZERO);
        mc.player.setPosition(spookyFreezePosition.x, spookyFreezePosition.y, spookyFreezePosition.z);
        mc.player.setVelocity(Vec3d.ZERO);
        spookyFreeze--;
        spookyPacketFreeze = true;
    }

    private void handleSpookySend(PacketEvent event) {
        if (!spookyPacketFreeze) {
            return;
        }
        if (!mode.isSelected("Spooky")) {
            spookyPacketFreeze = false;
            return;
        }
        if (event.getPacket() instanceof PlayerMoveC2SPacket) {
            event.cancel();
        } else if (event.getPacket() instanceof ClientTickEndC2SPacket) {
            spookyPacketFreeze = false;
        }
    }

    @Native
    private void handleMatrixTick() {
        if (pendingVelocity != null) {
            mc.player.setVelocity(pendingVelocity);
            pendingVelocity = null;
        }
        if (mc.player.hurtTime <= 0 || mc.player.isOnGround()) return;

        double yaw = Math.toRadians(mc.player.getYaw());
        double horizontal = Math.hypot(mc.player.getVelocity().x, mc.player.getVelocity().z);
        mc.player.setVelocity(-Math.sin(yaw) * horizontal, mc.player.getVelocity().y, Math.cos(yaw) * horizontal);
        mc.player.setSprinting((mc.player.age & 1) != 0);
    }

    @Native
    private void handleGrimTick() {
        if (!velocityFlag) return;
        if (correctionCooldown <= 0) {
            mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.Full(
                    mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYaw(), mc.player.getPitch(),
                    mc.player.isOnGround(), mc.player.horizontalCollision));
            mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(
                    PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK,
                    BlockPos.ofFloored(mc.player.getEntityPos()), Direction.DOWN));
        }
        velocityFlag = false;
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (!mode.isSelected("Jump Reset") || mc.player == null) {
            return;
        }

        if (mc.player.hurtTime <= 0) {
            knockbackVelocity = Vec3d.ZERO;
            return;
        }
        if (knockbackVelocity.lengthSquared() == 0.0D || (long) mc.player.age - lastPlayerDamageAge > 10) {
            return;
        }

        if (correctMovement.isValue()) {
            float yaw = movementYaw();
            double angle = MathHelper.wrapDegrees(
                    Math.toDegrees(Math.atan2(-knockbackVelocity.z, -knockbackVelocity.x)) - 90.0D - yaw);
            if (!(mc.options.forwardKey.isPressed() && Math.abs(angle) >= 140.0D)) {
                int forward = angle <= -45.0D || angle >= 45.0D
                        ? angle > 135.0D || angle < -135.0D ? -1 : 0
                        : 1;
                int sideways = angle < 45.0D || angle > 135.0D
                        ? angle > -45.0D || angle < -135.0D ? 0 : 1
                        : -1;
                event.setDirectional(forward > 0, forward < 0, sideways > 0, sideways < 0);
            }
        }
        if (mc.player.isOnGround() && (long) mc.player.age - lastVelocityAge <= 1
                && !mc.player.isTouchingWater() && !mc.player.isInLava() && !mc.player.isClimbing()) {
            event.setJumping(true);
        }
    }

    private float movementYaw() {
        Aura aura = Aura.getInstance();
        RotationController rotation = RotationController.INSTANCE;
        var plan = rotation.getCurrentRotationPlan();
        var screenWalk = ru.recoin.implement.features.modules.movement.ScreenWalk.getInstance();
        boolean targetCorrection = aura != null && aura.isState() && aura.isTargetCorrectionEnabled()
                && aura.getTarget() != null && aura.getTarget().isAlive()
                && (screenWalk == null || !screenWalk.isExternalInventorySwapBlocked());
        if (rotation.hasActiveRotation() && plan != null && (plan.isMoveCorrection() || targetCorrection)) {
            return rotation.getRotation().getYaw();
        }
        return mc.player.getYaw();
    }

    private void clearJumpReset() {
        knockbackVelocity = Vec3d.ZERO;
        lastPlayerDamageAge = Integer.MIN_VALUE;
        lastVelocityAge = Integer.MIN_VALUE;
    }
}
