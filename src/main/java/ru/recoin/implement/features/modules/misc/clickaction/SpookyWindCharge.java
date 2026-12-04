package ru.recoin.implement.features.modules.misc.clickaction;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;
import ru.recoin.implement.features.modules.misc.ClickAction;

public final class SpookyWindCharge extends AngleSmoothMode {
    private enum Phase { IDLE, AIM, THROW, RELEASE }

    private final ClickAction owner;
    private final RotationConfig rotation = new RotationConfig(this, true, true);
    private Phase phase = Phase.IDLE;
    private ClientPlayerEntity player;
    private ClientWorld world;
    private Slot slot;
    private Angle angle;
    private float baseYaw;
    private int aimTicks, requiredTicks, useWaitTicks, age, generation;
    private long lastThrow;
    private boolean previousUsing, suppressedUse;

    public SpookyWindCharge(ClickAction owner) {
        super("SpookyWindCharge");
        this.owner = owner;
    }

    public void start(Slot source) {
        if (active() || mc.player == null || mc.world == null || mc.interactionManager == null
                || PlayerInventoryComponent.isInventoryActionBusy()
                || System.currentTimeMillis() - lastThrow < 250L) return;
        player = mc.player;
        world = mc.world;
        slot = source;
        Angle current = RotationController.INSTANCE.getRotation();
        angle = new Angle(current.getYaw(), current.getPitch());
        baseYaw = current.getYaw();
        requiredTicks = !player.isSprinting() && player.input.playerInput.equals(net.minecraft.util.PlayerInput.DEFAULT) ? 1 : 2;
        aimTicks = useWaitTicks = age = 0;
        previousUsing = player.isUsingItem();
        suppressedUse = mc.options.useKey.isPressed();
        phase = Phase.AIM;
        generation++;
        player.setSprinting(false);
        mc.options.useKey.setPressed(false);
        if (player.isUsingItem()) mc.interactionManager.stopUsingItem(player);
    }

    public boolean active() {
        return phase != Phase.IDLE;
    }

    public boolean suppressesMovement() {
        return phase == Phase.AIM || phase == Phase.THROW;
    }

    public void updateRotation() {
        if (!active()) return;
        if (!valid() || !owner.isState() || ++age > 80) {
            reset();
            return;
        }
        if (phase == Phase.RELEASE && hasAuraTarget()) {
            finish(true);
            return;
        }
        if (phase == Phase.AIM) {
            float jitter = angle.getPitch() != 90.0F ? (float) ((Math.random() * 2.0D - 1.0D) * 0.35F) : 0.0F;
            angle = new Angle(baseYaw + jitter, step(angle.getPitch(), 90.0F, speed()));
            aimTicks++;
        } else if (phase == Phase.RELEASE) {
            Angle camera = AngleUtil.cameraAngle();
            float speed = speed();
            float yawDelta = MathHelper.wrapDegrees(camera.getYaw() - angle.getYaw());
            angle = new Angle(angle.getYaw() + MathHelper.clamp(yawDelta, -speed, speed),
                    step(angle.getPitch(), camera.getPitch(), speed));
            if (MathHelper.wrapDegrees(camera.getYaw() - angle.getYaw()) == 0.0F
                    && angle.getPitch() == camera.getPitch()) {
                finish(false);
                return;
            }
        }
        if (suppressesMovement() || suppressedUse) mc.options.useKey.setPressed(false);
        RotationController.INSTANCE.rotateTo(angle, 1, rotation, TaskPriority.CRITICAL_FOR_USER_PROTECTION, owner);
    }

    public void tick() {
        if (active() && !valid()) {
            reset();
            return;
        }
        if (phase == Phase.THROW) {
            player.setSprinting(false);
            return;
        }
        if (phase != Phase.AIM) return;
        player.setSprinting(false);
        boolean using = player.isUsingItem();
        if (using) {
            mc.options.useKey.setPressed(false);
            mc.interactionManager.stopUsingItem(player);
        }
        boolean waitUse = using || previousUsing;
        previousUsing = using;
        if (waitUse) {
            if (++useWaitTicks > 6) reset();
            return;
        }
        if (angle.getPitch() != 90.0F || aimTicks < requiredTicks
                || PlayerInventoryComponent.isInventoryActionBusy()) return;
        phase = Phase.THROW;
        int request = generation;
        Hand held = player.getMainHandStack().isOf(Items.WIND_CHARGE) ? Hand.MAIN_HAND
                : player.getOffHandStack().isOf(Items.WIND_CHARGE) ? Hand.OFF_HAND : null;
        if (held != null) {
            throwCharge(request, held);
        } else {
            Slot source = slot;
            if (source == null || !source.getStack().isOf(Items.WIND_CHARGE)) {
                reset();
                return;
            }
            if (!PlayerInventoryUtil.isBundleBackedSlot(source)) {
                source = PlayerInventoryUtil.resolveSlot(source);
                if (source == null) {
                    reset();
                    return;
                }
            }
            Slot useSource = source;
            ScreenWalkInventorySync.swapUseRestore(useSource, () -> throwCharge(request, Hand.MAIN_HAND));
        }
    }

    private void throwCharge(int request, Hand hand) {
        if (request != generation || phase != Phase.THROW || !valid() || !owner.isState()) return;
        if (!player.getStackInHand(hand).isOf(Items.WIND_CHARGE)
                || System.currentTimeMillis() - lastThrow < 250L) {
            reset();
            return;
        }
        Angle use = new Angle(angle.getYaw(), 90.0F);
        RotationController.setForcedInteractAngle(use);
        boolean accepted;
        try {
            accepted = mc.interactionManager.interactItem(player, hand).isAccepted();
        } finally {
            RotationController.setForcedInteractAngle(null);
        }
        if (accepted) {
            lastThrow = System.currentTimeMillis();
            owner.scheduleSpookyWindChargeJump();
        }
        phase = Phase.RELEASE;
    }

    public void input(InputEvent event) {
        if (suppressesMovement()) event.inputNone();
    }

    private boolean valid() {
        return player != null && mc.player == player && mc.world == world && mc.interactionManager != null;
    }

    private boolean hasAuraTarget() {
        Aura aura = Aura.getInstance();
        return aura != null && aura.isState() && aura.getTarget() != null && aura.getTarget().isAlive();
    }

    public void reset() {
        finish(false);
    }

    private void finish(boolean handoff) {
        generation++;
        phase = Phase.IDLE;
        slot = null;
        if (suppressedUse && valid() && PlayerIntersectionUtil.isKey(mc.options.useKey)) {
            mc.options.useKey.setPressed(true);
        }
        suppressedUse = false;
        RotationController.INSTANCE.release(owner, handoff);
    }

    private static float speed() {
        return 25.0F + (float) Math.random() * 10.0F;
    }

    private static float step(float current, float target, float speed) {
        return Math.abs(target - current) <= speed ? target : current + Math.copySign(speed, target - current);
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d point, Entity entity) {
        return target;
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
