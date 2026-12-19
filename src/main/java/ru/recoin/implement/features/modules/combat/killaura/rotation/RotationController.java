package ru.recoin.implement.features.modules.combat.killaura.rotation;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.EventManager;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.task.TaskProcessor;
import ru.recoin.core.Main;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.*;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.movement.ScreenWalk;
import ru.recoin.mixins.PlayerInteractItemC2SPacketAccessor;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RotationController implements QuickImports {
    public static RotationController INSTANCE = new RotationController();
    private static Angle forcedInteractAngle;

    public static void setForcedInteractAngle(Angle angle) {
        forcedInteractAngle = angle;
    }

    public static Angle getForcedInteractAngle() {
        return forcedInteractAngle;
    }

    RotationPlan lastRotationPlan;
    final TaskProcessor<RotationPlan> rotationPlanTaskProcessor = new TaskProcessor<>();
    Angle currentAngle, previousAngle, serverAngle = Angle.DEFAULT;
    Module lastRotationProvider;
    Angle auraCameraAngle, previousAuraCameraAngle;
    int resetTicks;
    boolean funTimeMovementTickPending;

    public RotationController() {
        Main.getInstance().getEventManager().register(this);
    }

    public void setRotation(Angle value) {
        if (value == null) {
            this.previousAngle = this.currentAngle != null ? this.currentAngle : AngleUtil.cameraAngle();
        } else {
            this.previousAngle = this.currentAngle;
        }
        this.currentAngle = value;
        if (value != null && lastRotationProvider instanceof Aura) {
            previousAuraCameraAngle = auraCameraAngle != null ? auraCameraAngle : AngleUtil.cameraAngle();
            auraCameraAngle = value;
        }
    }

    public Angle getRotation() {
        return currentAngle != null ? currentAngle : AngleUtil.cameraAngle();
    }

    public boolean hasActiveRotation() {
        return currentAngle != null;
    }

    public Angle getPreviousRotation() {
        if (currentAngle != null && previousAngle != null) {
            return previousAngle;
        }

        if (mc.player == null) {
            return Angle.DEFAULT;
        }

        return new Angle(mc.player.lastYaw, mc.player.lastPitch);
    }

    public Angle getMoveRotation() {
        RotationPlan rotationPlan = getCurrentRotationPlan();
        return currentAngle != null && rotationPlan != null && rotationPlan.isMoveCorrection() ? currentAngle : AngleUtil.cameraAngle();
    }

    public RotationPlan getCurrentRotationPlan() {
        return rotationPlanTaskProcessor.fetchActiveTaskValue() != null ? rotationPlanTaskProcessor.fetchActiveTaskValue() : lastRotationPlan;
    }

    public void rotateTo(Angle.VecRotation vecRotation, LivingEntity entity, int reset, RotationConfig configurable, TaskPriority taskPriority, Module provider) {
        rotateTo(configurable.createRotationPlan(vecRotation.getAngle(), vecRotation.getVec(), entity, reset), taskPriority, provider);
    }

    public void rotateTo(Angle angle, int reset, RotationConfig configurable, TaskPriority taskPriority, Module provider) {
        rotateTo(configurable.createRotationPlan(angle,angle.toVector(),null, reset), taskPriority, provider);
    }

    public void rotateTo(Angle angle, RotationConfig configurable, TaskPriority taskPriority, Module provider) {
        rotateTo(configurable.createRotationPlan(angle,angle.toVector(),null,1), taskPriority, provider);
    }

    public void rotateTo(RotationPlan plan, TaskPriority taskPriority, Module provider) {
        rotateTo(plan, 1, taskPriority, provider);
    }

    public void rotateTo(RotationPlan plan, int ticks, TaskPriority taskPriority, Module provider) {
        rotationPlanTaskProcessor.addTask(new TaskProcessor.Task<>(ticks, taskPriority.getPriority(), provider, plan));
        Module activeProvider = rotationPlanTaskProcessor.fetchActiveTaskProvider();
        if (activeProvider != null) {
            lastRotationProvider = activeProvider;
        }
    }

    public void update() {
        RotationPlan activeTaskPlan = rotationPlanTaskProcessor.fetchActiveTaskValue();
        Module activeTaskProvider = rotationPlanTaskProcessor.fetchActiveTaskProvider();
        RotationPlan activePlan = activeTaskPlan != null ? activeTaskPlan : lastRotationPlan;
        if (activePlan == null) return;

        Angle clientAngle = AngleUtil.cameraAngle();
        boolean resetting = activeTaskPlan == null;
        if (!resetting) {
            resetTicks = 0;
            lastRotationProvider = activeTaskProvider;
        } else {
            resetTicks++;
        }
        if (resetting && lastRotationPlan != null) {
            Angle resetAngle = activePlan.getResetAngle(clientAngle);
            double differenceFromCurrentToPlayer = computeRotationDifference(serverAngle, resetAngle);
            boolean resetReady = activePlan.getAngleSmooth() instanceof ru.recoin.implement.features.modules.combat.killaura.rotation.angle.FunTimeSmoothMode funTime
                    ? funTime.canCompleteReset()
                    : activePlan.getAngleSmooth() instanceof ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SpookyTimeTestSmoothMode spookyTest
                    ? spookyTest.canCompleteReset(getRotation(), resetAngle)
                    : differenceFromCurrentToPlayer < activePlan.getResetThreshold();
            if (activePlan.getTicksUntilReset() <= resetTicks && resetReady) {
                activePlan.getAngleSmooth().onResetComplete();
                setRotation(null);
                lastRotationPlan = null;
                lastRotationProvider = null;
                resetTicks = 0;
                return;
            }
        }

        if (!resetting && activeTaskProvider instanceof Aura aura && aura.isAirStuckTargetRotationActive()) {
            snapCameraRotation(activePlan.getAngle());
            lastRotationPlan = activePlan;
            return;
        }

        Angle nextAngle = activePlan.nextRotation(currentAngle != null ? currentAngle : clientAngle, resetting);
        Angle newAngle = (activePlan.getAngleSmooth() instanceof ru.recoin.implement.features.modules.misc.clickaction.SpookyWindCharge
                || activePlan.getAngleSmooth() instanceof ru.recoin.implement.features.modules.combat.killaura.rotation.angle.ReallyWorldSmoothMode
                || activePlan.getAngleSmooth().snapsSensitivity())
                ? nextAngle
                : nextAngle.adjustSensitivity();
        setRotation(newAngle);
        applyCameraRotation(newAngle);
        lastRotationPlan = activePlan;
    }

    public static double computeRotationDifference(Angle a, Angle b) {
        return Math.hypot(Math.abs(computeAngleDifference(a.getYaw(), b.getYaw())), Math.abs(a.getPitch() - b.getPitch()));
    }

    public static float computeAngleDifference(float a, float b) {
        return MathHelper.wrapDegrees(a - b);
    }

    public void snapCameraRotation(Angle angle) {
        if (mc.player == null) return;
        Angle snapped = new Angle(
                mc.player.getYaw() + MathHelper.wrapDegrees(angle.getYaw() - mc.player.getYaw()),
                MathHelper.clamp(angle.getPitch(), -90.0F, 90.0F)
        ).adjustSensitivity();
        applyPlayerRotation(snapped);
        mc.player.bodyYaw = snapped.getYaw();
        mc.player.lastBodyYaw = snapped.getYaw();
        setRotation(snapped);
        previousAngle = snapped;
        auraCameraAngle = previousAuraCameraAngle = snapped;
    }

    private void applyPlayerRotation(Angle angle) {
        float yaw = angle.getYaw();
        float pitch = MathHelper.clamp(angle.getPitch(), -90.0F, 90.0F);
        mc.player.setYaw(yaw);
        mc.player.setPitch(pitch);
        mc.player.lastYaw = yaw;
        mc.player.lastPitch = pitch;
        mc.player.headYaw = yaw;
        mc.player.lastHeadYaw = yaw;
    }

    private Vec3d fixVelocity(Vec3d currVelocity, Vec3d movementInput, float speed) {
        if (currentAngle != null) {
            float yaw = currentAngle.getYaw();
            double d = movementInput.lengthSquared();

            if (d < 1.0E-7) {
                return Vec3d.ZERO;
            } else {
                Vec3d vec3d = (d > 1.0 ? movementInput.normalize() : movementInput).multiply(speed);

                float f = MathHelper.sin(yaw * 0.017453292f);
                float g = MathHelper.cos(yaw * 0.017453292f);

                return new Vec3d(vec3d.getX() * g - vec3d.getZ() * f, vec3d.getY(), vec3d.getZ() * g + vec3d.getX() * f);
            }
        }
        return currVelocity;
    }

    public void clear() {
        rotationPlanTaskProcessor.activeTasks.clear();
        resetTicks = 0;
        lastRotationProvider = null;
    }

    public void release(Module provider) {
        release(provider, false);
    }

    public void release(Module provider, boolean preserveRotation) {
        rotationPlanTaskProcessor.removeProvider(provider);
        if (lastRotationProvider != provider) return;
        if (!preserveRotation && provider instanceof ru.recoin.implement.features.modules.misc.ClickAction) {
            currentAngle = auraCameraAngle != null && Aura.getInstance().isRenderCameraRotationActive()
                    ? auraCameraAngle : AngleUtil.cameraAngle();
            previousAngle = currentAngle;
        }

        RotationPlan nextPlan = rotationPlanTaskProcessor.fetchActiveTaskValue();
        if (nextPlan != null) {
            lastRotationPlan = nextPlan;
            lastRotationProvider = rotationPlanTaskProcessor.fetchActiveTaskProvider();
        } else {
            lastRotationPlan = null;
            lastRotationProvider = null;
            if (!preserveRotation) setRotation(null);
        }
        resetTicks = 0;
    }

    public void resetImmediately() {
        rotationPlanTaskProcessor.activeTasks.clear();
        lastRotationPlan = null;
        lastRotationProvider = null;
        resetTicks = 0;
        setRotation(null);
        auraCameraAngle = previousAuraCameraAngle = null;
    }

    public Angle getAuraCameraAngle() {
        return auraCameraAngle != null ? auraCameraAngle : AngleUtil.cameraAngle();
    }

    public Angle getPreviousAuraCameraAngle() {
        return previousAuraCameraAngle != null ? previousAuraCameraAngle : getAuraCameraAngle();
    }

    public void tickTasks() {
        rotationPlanTaskProcessor.tick(1);
    }

    private void applyCameraRotation(Angle angle) {
        if (lastRotationProvider instanceof ru.recoin.implement.features.modules.misc.ClickAction) return;
        Aura aura = Aura.getInstance();
        if (mc.player != null && aura != null && aura.isState() && aura.isCameraRotationEnabled()
                && aura.getTarget() != null) {
            if (aura.isRenderCameraRotationActive()) return;
            mc.player.setYaw(angle.getYaw());
            mc.player.setPitch(angle.getPitch());
        }
    }

    @EventHandler
    public void onPlayerVelocityStrafe(PlayerVelocityStrafeEvent e) {
        RotationPlan currentRotationPlan = getCurrentRotationPlan();
        Aura aura = Aura.getInstance();
        boolean targetCorrection = aura != null && aura.isState() && aura.isTargetCorrectionEnabled()
                && aura.getTarget() != null && aura.getTarget().isAlive()
                && (ScreenWalk.getInstance() == null || !ScreenWalk.getInstance().isExternalInventorySwapBlocked());
        if (currentRotationPlan != null && (currentRotationPlan.isMoveCorrection() || targetCorrection)) {
            e.setVelocity(fixVelocity(e.getVelocity(), e.getMovementInput(), e.getSpeed()));
        }
    }

    @EventHandler
    public void onTick(GlobalTickEvent e) {
        Aura aura = Aura.getInstance();
        funTimeMovementTickPending = aura != null && aura.isState()
                && (aura.getAimMode().isSelected("FunTime") || aura.isFunTimeModel());
        if (!funTimeMovementTickPending) updateRotations();
    }

    public void beforePlayerMovement() {
        if (!funTimeMovementTickPending) return;
        funTimeMovementTickPending = false;
        updateRotations();
    }

    @EventHandler
    public void onSpookyPlayerTick(TickEvent event) {
        // Update on both MinecraftClient.tick and ClientPlayerEntity.tick.
        RotationPlan plan = rotationPlanTaskProcessor.fetchActiveTaskValue();
        Module provider = rotationPlanTaskProcessor.fetchActiveTaskProvider();
        if (mc.player != null && mc.world != null && provider instanceof Aura aura && aura.isState()
                && aura.getTarget() != null && aura.getTarget().isAlive() && plan != null
                && plan.getAngleSmooth() instanceof ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SpookyTimeTestSmoothMode) {
            update();
        }
    }

    private void updateRotations() {
        tickTasks();
        EventManager.callEvent(new RotationUpdateEvent(EventType.PRE));
        update();
        EventManager.callEvent(new RotationUpdateEvent(EventType.POST));
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend() && event.getPacket() instanceof PlayerInteractItemC2SPacket useItem) {
            if (forcedInteractAngle != null || currentAngle != null) {
                Angle packetAngle = forcedInteractAngle != null ? forcedInteractAngle : currentAngle;
                PlayerInteractItemC2SPacketAccessor accessor = (PlayerInteractItemC2SPacketAccessor) useItem;
                accessor.recoin$setYaw(packetAngle.getYaw());
                accessor.recoin$setPitch(packetAngle.getPitch());
            }
        }

        if (!event.isCancelled()) switch (event.getPacket()) {
            case PlayerMoveC2SPacket player when player.changesLook() -> serverAngle = new Angle(player.getYaw(1), player.getPitch(1));
            case PlayerPositionLookS2CPacket player -> serverAngle = new Angle(player.change().yaw(), player.change().pitch());
            default -> {}
        }
    }

}
