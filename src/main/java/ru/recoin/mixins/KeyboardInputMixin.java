package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.entity.Entity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.core.Main;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationPlan;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.movement.AirStuck;
import ru.recoin.implement.features.modules.movement.AutoSprint;
import ru.recoin.implement.features.modules.movement.ScreenWalk;

@Mixin(KeyboardInput.class)
public class KeyboardInputMixin extends InputMixin {

    @ModifyExpressionValue(method = "tick", at = @At(value = "NEW", target = "(ZZZZZZZ)Lnet/minecraft/util/PlayerInput;"))
    private PlayerInput tickHook(PlayerInput original) {
        InputEvent event = new InputEvent(original);
        EventManager.callEvent(event);
        AirStuck airStuck = AirStuck.getInstance();
        if (airStuck != null) airStuck.onTestInput(event);
        PlayerInventoryComponent.input(event);
        ru.recoin.implement.features.modules.misc.ClickAction clickAction = ru.recoin.implement.features.modules.misc.ClickAction.getInstance();
        if (clickAction != null && clickAction.isSpookyWindChargeMovementSuppressed()) return PlayerInput.DEFAULT;
        PlayerInput input = event.isServerRelative() ? event.getInput() : transformInput(event.getInput());
        if (ru.recoin.implement.features.modules.combat.ShiftTap.getInstance().isTapping()) {
            input = new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), input.jump(), true, input.sprint());
        }
        if (Main.getInstance().getAttackPerpetrator().getAttackHandler().isLegitSprintResetActive()
                && (input.forward() != input.backward() || input.left() != input.right()) && input.sprint()) {
            input = new PlayerInput(input.forward(), input.backward(), input.left(), input.right(),
                    input.jump(), input.sneak(), false);
        }
        if (airStuck != null && airStuck.isRakejTestSneakBlocked()) {
            input = new PlayerInput(input.forward(), input.backward(), input.left(), input.right(),
                    input.jump(), false, input.sprint());
        }
        return input;
    }

    @Unique
    private PlayerInput transformInput(PlayerInput input) {
        Aura aura = Aura.getInstance();
        ScreenWalk screenWalk = ScreenWalk.getInstance();
        boolean swapBlocked = screenWalk != null && (screenWalk.isExternalInventorySwapBlocked()
                || screenWalk.isExternalInventorySwapSyncing() || screenWalk.isInventorySyncBusy());
        if (!PlayerInventoryComponent.canMove || swapBlocked) {
            if (aura != null && aura.isState() && aura.isTargetCorrectionEnabled()) {
                return new PlayerInput(false, false, false, false, input.jump(), input.sneak(), false);
            }
            return input;
        }
        RotationController rotationController = RotationController.INSTANCE;
        Angle angle = rotationController.getCurrentAngle();
        RotationPlan configurable = rotationController.getCurrentRotationPlan();

        if (mc.player == null) {
            return input;
        }

        Entity auraTarget = aura == null ? null : aura.getTarget();
        if (aura != null && aura.isState() && aura.isTargetCorrectionEnabled() && isCurrentAuraTarget(auraTarget)) {
            return transformTargetInput(input, angle != null ? angle : ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil.cameraAngle(), auraTarget);
        }
        if (angle == null || configurable == null || !configurable.isMoveCorrection()) {
            return input;
        }

        float baseYaw;
        if (!configurable.isFreeCorrection() && Aura.getInstance().isState() && configurable.getEntity() != null) {
            baseYaw = getFocusedYaw(configurable.getEntity());
        } else {
            baseYaw = mc.player.getYaw();
        }

        return transformFocusedInput(input, angle, baseYaw);
    }

    @Unique
    private boolean isCurrentAuraTarget(Entity target) {
        Aura aura = Aura.getInstance();
        return target != null
                && aura.getTarget() == target
                && target.isAlive()
                && !target.isRemoved();
    }

    @Unique
    private PlayerInput transformTargetInput(PlayerInput input, Angle angle, Entity target) {
        if (target == null) {
            return input;
        }

        boolean sprint = input.sprint();
        Aura aura = Aura.getInstance();
        if (AutoSprint.getInstance().isState() && aura.getTarget() != null) {
            var attackHandler = Main.getInstance().getAttackPerpetrator().getAttackHandler();
            sprint = AutoSprint.getInstance().tickStop == 0
                    && !attackHandler.isSprintHoldActive()
                    && !attackHandler.shouldPauseSprint(aura.getConfig())
                    && !attackHandler.isPacketSprintResetActive()
                    && !attackHandler.isAdaptiveAttackPending();
        }
        return transformFocusedInput(new PlayerInput(true, false, false, false, input.jump(), input.sneak(), sprint), angle, getFocusedYaw(target));
    }

    @Unique
    private PlayerInput transformFocusedInput(PlayerInput input, Angle angle, float baseYaw) {
        float forward = KeyboardInput.getMovementMultiplier(input.forward(), input.backward());
        float strafe = KeyboardInput.getMovementMultiplier(input.left(), input.right());
        if (forward == 0.0F && strafe == 0.0F) {
            return input;
        }

        double movementAngle = MathHelper.wrapDegrees(Math.toDegrees(a(baseYaw, forward, strafe)));
        float closestForward = 0.0F;
        float closestStrafe = 0.0F;
        float closestDifference = Float.MAX_VALUE;

        float f = -1.0F;
        while (f <= 1.0F) {
            float pf = f;
            float f2 = -1.0F;
            while (f2 <= 1.0F) {
                float ps = f2;
                if (pf != 0.0F || ps != 0.0F) {
                    double predictedAngle = MathHelper.wrapDegrees(Math.toDegrees(a(angle.getYaw(), pf, ps)));
                    float difference = (float) Math.abs(movementAngle - predictedAngle);
                    if (difference < closestDifference) {
                        closestDifference = difference;
                        closestForward = pf;
                        closestStrafe = ps;
                    }
                }
                f2 = ps + 1.0F;
            }
            f = pf + 1.0F;
        }

        boolean sprint = input.sprint();
        Aura aura = Aura.getInstance();
        if (AutoSprint.getInstance().isState() && closestForward > 0.0F) {
            var attackHandler = Main.getInstance().getAttackPerpetrator().getAttackHandler();
            boolean auraPause = aura != null && aura.isState() && aura.getTarget() != null
                    && (attackHandler.isSprintHoldActive()
                    || attackHandler.shouldPauseSprint(aura.getConfig())
                    || attackHandler.isPacketSprintResetActive()
                    || attackHandler.isAdaptiveAttackPending());
            if (!auraPause && AutoSprint.getInstance().tickStop == 0) {
                sprint = true;
            }
        }

        return new PlayerInput(closestForward > 0.0F, closestForward < 0.0F, closestStrafe > 0.0F, closestStrafe < 0.0F, input.jump(), input.sneak(), sprint);
    }

    @Unique
    private float getFocusedYaw(Entity target) {
        if (target == null) {
            return mc.player.getYaw();
        }

        double dx = target.getX() - mc.player.getX();
        double dz = target.getZ() - mc.player.getZ();
        return MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F);
    }

    @Unique
    private static double a(float rotationYaw, double moveForward, double moveStrafing) {
        float f;
        float f2;
        float f3;
        float f4 = moveForward < 0.0D ? rotationYaw + 180.0F : rotationYaw;
        if (moveStrafing > 0.0D) {
            if (moveForward < 0.0D) {
                f3 = -0.5F;
            } else {
                f3 = moveForward > 0.0D ? 0.5F : 1.0F;
            }
            f = (-90.0F) * f3;
        } else if (moveStrafing < 0.0D) {
            if (moveForward < 0.0D) {
                f2 = -0.5F;
            } else {
                f2 = moveForward > 0.0D ? 0.5F : 1.0F;
            }
            f = 90.0F * f2;
        } else {
            f = 0.0F;
        }
        return Math.toRadians(f4 + f);
    }
}
