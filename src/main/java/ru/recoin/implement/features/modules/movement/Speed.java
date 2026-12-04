package ru.recoin.implement.features.modules.movement;

import com.adl.nativeprotect.Native;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Speed extends Module {
    SelectSetting mode = new SelectSetting("Mode", "Select speed mode")
            .value("Vanilla", "Grim Collision", "Grim 72", "NCP", "Matrix JB")
            .selected("Vanilla");

    ValueSetting speed = new ValueSetting("Speed", "Vanilla movement speed")
            .setValue(0.35F)
            .range(0.1F, 2.0F)
            .step(0.05F)
            .visible(() -> mode.isSelected("Vanilla"));

    ValueSetting grimSlowRate = new ValueSetting("Скорость", "Grim 72 timer after synchronization")
            .setValue(0.4F).range(0.0F, 2.0F).step(0.1F).visible(() -> mode.isSelected("Grim 72"));
    ValueSetting grimFastRate = new ValueSetting("Скорость 2", "Grim 72 timer after relative movement")
            .setValue(3.4F).range(1.0F, 5.0F).step(0.1F).visible(() -> mode.isSelected("Grim 72"));
    @NonFinal
    transient int grim72Moves;
    @NonFinal
    transient volatile float grim72Rate = 1.0F;

    BooleanSetting useTimer = new BooleanSetting("Таймер", "Speeds up the game timer")
            .setValue(false).visible(() -> mode.isSelected("NCP") || mode.isSelected("Matrix JB"));
    ValueSetting timerSpeed = new ValueSetting("Скорость таймера", "Timer speed while falling")
            .setValue(1.088F).range(1.0F, 2.0F).step(0.001F)
            .visible(() -> mode.isSelected("Matrix JB") && useTimer.isValue());
    BooleanSetting pauseLiquids = new BooleanSetting("Пауза в жидкости", "Pause speed in water and lava")
            .setValue(false).visible(() -> mode.isSelected("NCP") || mode.isSelected("Matrix JB"));
    BooleanSetting pauseSneaking = new BooleanSetting("Пауза в приседе", "Pause speed while sneaking")
            .setValue(false).visible(() -> mode.isSelected("NCP") || mode.isSelected("Matrix JB"));

    @NonFinal
    transient double ncpMoveSpeed = BASE_SPEED;
    @NonFinal
    transient int ncpStage = 1;
    @NonFinal
    transient int ncpTickCounter;
    @NonFinal
    transient float ncpLastForward;
    @NonFinal
    transient volatile float modeTimerRate = 1.0F;

    @NonFinal
    int restoreSlot = -1;

    private static final double BASE_SPEED = 0.2873D;

    public static Speed getInstance() {
        return Instance.get(Speed.class);
    }

    public Speed() {
        super("Speed", "Speed", ModuleCategory.MOVEMENT);
        setup(mode, speed, grimSlowRate, grimFastRate, useTimer, timerSpeed, pauseLiquids, pauseSneaking);
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        if (mc.player == null) return;
        if (mode.isSelected("NCP")) {
            moveNcp(event);
            return;
        }
        if (!MovingUtil.hasPlayerMovement()) {
            return;
        }
        if (mode.isSelected("Vanilla")) {
            double[] motion = MovingUtil.calculateDirection(speed.getValue());
            event.setMovement(new Vec3d(motion[0], event.getMovement().y, motion[1]));
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!mode.isSelected("Grim 72")) resetGrim72();
        if (mode.isSelected("RW")) mode.setSelected("Vanilla");
        if (!mode.isSelected("NCP") && !mode.isSelected("Matrix JB")) modeTimerRate = 1.0F;
        if (mode.isSelected("Matrix JB")) {
            tickMatrixJump();
            return;
        }

        if (mode.isSelected("FunTime Elytra")) {
            tickFunTimeElytra();
            return;
        }
        if (!MovingUtil.hasPlayerMovement()) return;
        if (mode.isSelected("Grim Collision") || mode.isSelected("Grim")) {
            double radius = 0.5D;
            double boost = 0.07D;
            int collisions = 0;
            for (Entity entity : mc.world.getEntities()) {
                if (entity != mc.player && !(entity instanceof ArmorStandEntity)
                        && (entity instanceof LivingEntity || entity instanceof BoatEntity)
                        && mc.player.getBoundingBox().expand(radius).intersects(entity.getBoundingBox())) collisions++;
            }
            if (collisions > 0) {
                double[] motion = MovingUtil.calculateDirection(boost * collisions);
                mc.player.addVelocity(motion[0], 0D, motion[1]);
            }
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (!mode.isSelected("FunTime Elytra") || event.getType() != EventType.PRE
                || mc.player == null || findElytraHotbarSlot() == -1) {
            return;
        }
        RotationController.INSTANCE.rotateTo(
                AngleUtil.pitch(90.0F),
                2,
                new RotationConfig(true, true),
                TaskPriority.HIGH_IMPORTANCE_3,
                this
        );
    }

    @EventHandler
    public void onPostMotion(PostMotionEvent event) {
        if (mode.isSelected("Grim 72")) {
            if (!canGrim72Move()) {
                resetGrim72();
            } else if (grim72Moves % 2 == 0) {
                grim72Rate = grimSlowRate.getValue();
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(
                        mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(
                        mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
            }
        }
        if (restoreSlot == -1 || mc.player == null || mc.player.networkHandler == null) return;
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(restoreSlot));
        restoreSlot = -1;
    }

    @Native
    private void tickFunTimeElytra() {
        if (mc.player.networkHandler == null || mc.interactionManager == null) return;
        int elytraSlot = findElytraHotbarSlot();
        if (elytraSlot == -1) return;
        if (Math.abs(RotationController.INSTANCE.getServerAngle().getPitch() - 90.0F) > 2.0F) return;

        restoreSlot = mc.player.getInventory().getSelectedSlot();
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(elytraSlot));
        swapWithOffhand();
        PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND);
        mc.player.startGliding();
        mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(
                mc.player,
                ClientCommandC2SPacket.Mode.START_FALL_FLYING
        ));
        swapWithOffhand();
    }

    private int findElytraHotbarSlot() {
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(Items.ELYTRA)) return slot;
        }
        return -1;
    }

    private void swapWithOffhand() {
        mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(
                PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                BlockPos.ORIGIN,
                Direction.DOWN
        ));
    }

    private void moveNcp(MoveEvent event) {
        if (isSpeedPaused() || mc.player.getAbilities().flying || mc.player.isGliding()
                || mc.player.getHungerManager().getFoodLevel() <= 6) return;
        Vec3d movement = event.getMovement();
        if (!MovingUtil.hasPlayerMovement()) {
            modeTimerRate = 1.0F;
            event.setMovement(new Vec3d(0.0D, movement.y, 0.0D));
            return;
        }
        modeTimerRate = useTimer.isValue() ? 1.088F : 1.0F;
        float forward = mc.player.input.getMovementInput().y;
        double deltaX = mc.player.getX() - mc.player.lastX;
        double deltaZ = mc.player.getZ() - mc.player.lastZ;
        double delta = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
        double lastSpeed = forward <= 0.0F && ncpLastForward > 0.0F ? delta * 0.66D : delta;
        double motionY = movement.y;
        if (ncpStage == 1 && mc.player.isOnGround() && !mc.player.horizontalCollision) {
            motionY = jumpVelocity();
            mc.player.setVelocity(mc.player.getVelocity().x, motionY, mc.player.getVelocity().z);
            ncpMoveSpeed *= 2.149D;
            ncpStage = 2;
        } else if (ncpStage == 2) {
            ncpMoveSpeed = lastSpeed - 0.66D * (lastSpeed - baseSpeed());
            ncpStage = 3;
        } else {
            boolean blocked = mc.world.getBlockCollisions(mc.player,
                    mc.player.getBoundingBox().offset(0.0D, mc.player.getVelocity().y, 0.0D)).iterator().hasNext();
            if (blocked || mc.player.verticalCollision) ncpStage = 1;
            ncpMoveSpeed = lastSpeed - lastSpeed / 159.0D;
        }
        ncpMoveSpeed = Math.max(ncpMoveSpeed, baseSpeed());
        double longCap = forward < 1.0F ? 0.465D : 0.576D;
        double shortCap = forward < 1.0F ? 0.44D : 0.57D;
        var speedEffect = mc.player.getStatusEffect(net.minecraft.entity.effect.StatusEffects.SPEED);
        if (speedEffect != null) {
            double factor = 1.0D + 0.2D * (speedEffect.getAmplifier() + 1);
            longCap *= factor;
            shortCap *= factor;
        }
        var slowness = mc.player.getStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
        if (slowness != null) {
            double factor = 1.0D + 0.2D * (slowness.getAmplifier() + 1);
            longCap /= factor;
            shortCap /= factor;
        }
        ncpMoveSpeed = Math.min(ncpMoveSpeed, ncpTickCounter > 25 ? longCap : shortCap);
        if (ncpTickCounter++ > 50) ncpTickCounter = 0;
        double[] motion = MovingUtil.calculateDirection(ncpMoveSpeed);
        event.setMovement(new Vec3d(motion[0], motionY, motion[1]));
        ncpLastForward = forward;
    }

    private void tickMatrixJump() {
        if (isSpeedPaused()) return;
        boolean groundBelow = mc.world.getBlockCollisions(mc.player,
                mc.player.getBoundingBox().expand(0.5D, 0.0D, 0.5D).offset(0.0D, -1.0D, 0.0D)).iterator().hasNext();
        if (MovingUtil.hasPlayerMovement() && groundBelow && mc.player.fallDistance <= 0.0D) {
            modeTimerRate = 1.0F;
            mc.player.setOnGround(true);
            mc.player.jump();
            return;
        }
        if (mc.player.fallDistance > 0.0D && useTimer.isValue()) {
            modeTimerRate = timerSpeed.getValue();
            mc.player.addVelocity(0.0D, -0.003D, 0.0D);
        }
    }

    private boolean isSpeedPaused() {
        return pauseLiquids.isValue() && (mc.player.isTouchingWater() || mc.player.isInLava())
                || pauseSneaking.isValue() && mc.player.isSneaking();
    }

    private double baseSpeed() {
        var speedEffect = mc.player.getStatusEffect(net.minecraft.entity.effect.StatusEffects.SPEED);
        return speedEffect == null ? BASE_SPEED : BASE_SPEED * (1.0D + 0.2D * (speedEffect.getAmplifier() + 1));
    }

    private double jumpVelocity() {
        float multiplier = mc.world.getBlockState(mc.player.getBlockPos()).getBlock().getJumpVelocityMultiplier();
        if (multiplier == 1.0F) {
            multiplier = mc.world.getBlockState(BlockPos.ofFloored(mc.player.getX(),
                    mc.player.getBoundingBox().minY - 0.500001D, mc.player.getZ())).getBlock().getJumpVelocityMultiplier();
        }
        var jumpBoost = mc.player.getStatusEffect(net.minecraft.entity.effect.StatusEffects.JUMP_BOOST);
        return 0.42F * multiplier + (jumpBoost == null ? 0.0F : 0.1F * (jumpBoost.getAmplifier() + 1));
    }

    public float getModeTimerRate() {
        return isState() && mc.player != null && mc.world != null
                && (mode.isSelected("NCP") || mode.isSelected("Matrix JB")) ? modeTimerRate : 1.0F;
    }

    private void resetNcp() {
        ncpStage = 1;
        ncpTickCounter = 0;
        ncpMoveSpeed = BASE_SPEED;
        ncpLastForward = 0.0F;
        modeTimerRate = 1.0F;
    }

    public boolean isFunTimeElytraMode() {
        return isState() && mode.isSelected("FunTime Elytra");
    }

    public void afterGrim72RelativeMovement() {
        if (!isState() || !mode.isSelected("Grim 72")) return;
        if (!canGrim72Move()) {
            resetGrim72();
            return;
        }
        grim72Rate = grimFastRate.getValue();
        if (grim72Moves > 3) {
            double boost = 0.03;
            if (grim72Moves % 2 == 0) {
                mc.player.setVelocity(mc.player.getVelocity().add(0.0, 0.03, 0.0));
                boost = mc.player.isOnGround() ? 0.085 : 0.03;
            }
            double[] direction = grim72KeyDirection();
            mc.player.setVelocity(mc.player.getVelocity().add(direction[0] * boost, 0.0, direction[1] * boost));
        }
        grim72Moves++;
    }

    private double[] grim72KeyDirection() {
        boolean right = mc.options.rightKey.isPressed();
        boolean left = mc.options.leftKey.isPressed();
        boolean forward = mc.options.forwardKey.isPressed();
        boolean back = mc.options.backKey.isPressed();
        if (!right && !left && !forward && !back) return new double[]{0.0, 0.0};
        float yaw = mc.player.getYaw();
        if (back) yaw -= 180.0F;
        if ((back || forward) && (!back || !forward)) {
            if (yaw == mc.player.getYaw()) {
                if (left) yaw -= 45.0F;
                if (right) yaw += 45.0F;
            } else {
                if (left) yaw += 45.0F;
                if (right) yaw -= 45.0F;
            }
        } else {
            if (left) yaw -= 90.0F;
            if (right) yaw += 90.0F;
        }
        yaw = net.minecraft.util.math.MathHelper.wrapDegrees(yaw);
        if (yaw == -1.0F) return new double[]{0.0, 0.0};
        double radians = Math.toRadians(yaw);
        return new double[]{-Math.sin(radians), Math.cos(radians)};
    }

    private boolean canGrim72Move() {
        return mc.player != null && mc.world != null && mc.player.networkHandler != null
                && MovingUtil.hasPlayerMovement() && !mc.player.hasVehicle() && !mc.player.getAbilities().flying;
    }

    public boolean isGrim72Mode() {
        return isState() && mode.isSelected("Grim 72");
    }

    public float getGrim72TimerRate() {
        return isGrim72Mode() && mc.player != null && mc.world != null ? grim72Rate : 1.0F;
    }

    private void resetGrim72() {
        grim72Moves = 0;
        grim72Rate = 1.0F;
    }

    @EventHandler
    public void onGrim72Packet(PacketEvent event) {
        if (event.isReceive() && event.getPacket() instanceof PlayerPositionLookS2CPacket
                && isGrim72Mode()) {
            mc.execute(() -> {
                if (!isGrim72Mode() || !canGrim72Move()) return;
                if (grim72Moves % 2 == 1) grim72Moves++;
                grim72Rate = 1.0F;
            });
        }
    }

    @EventHandler
    public void onGrim72WorldLoad(WorldLoadEvent event) {
        resetGrim72();
    }

    @Override
    public void activate() {
        resetGrim72();
        resetNcp();
        super.activate();
    }

    @Override
    public void deactivate() {
        resetGrim72();
        resetNcp();
        if (restoreSlot != -1 && mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(restoreSlot));
        }
        restoreSlot = -1;
        RotationController.INSTANCE.release(this);
        super.deactivate();
    }
}
