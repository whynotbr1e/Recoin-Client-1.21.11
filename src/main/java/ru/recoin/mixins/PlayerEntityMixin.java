package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.implement.events.block.PushEvent;
import ru.recoin.implement.events.player.KeepSprintEvent;
import ru.recoin.implement.events.player.SwimmingEvent;
import ru.recoin.implement.features.modules.combat.KeepSprint;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin implements QuickImports {

    @Inject(method = "playAttackSound", at = @At("HEAD"), cancellable = true)
    private void recoin$replaceAttackSound(SoundEvent sound, CallbackInfo ci) {
        if ((Object) this == mc.player && SoundManager.shouldReplaceCustomHitSound()) {
            ci.cancel();
        }
    }

    @Inject(method = "isPushedByFluids", at = @At("HEAD"), cancellable = true)
    public void isPushedByFluids(CallbackInfoReturnable<Boolean> cir) {
        if (!EventManager.hasSubscribers(PushEvent.class)) return;
        PushEvent event = new PushEvent(PushEvent.Type.WATER);
        EventManager.callEvent(event);

        if (event.isCancelled()) {
            cir.setReturnValue(false);
        }
    }

    @WrapOperation(
            method = "knockbackTarget(Lnet/minecraft/entity/Entity;FLnet/minecraft/util/math/Vec3d;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/player/PlayerEntity;setVelocity(Lnet/minecraft/util/math/Vec3d;)V"
            ),
            require = 0
    )
    private void recoin$keepSprintVelocity(PlayerEntity instance, Vec3d velocity, Operation<Void> original) {
        if ((Object) this == mc.player) {
            KeepSprint keepSprint = KeepSprint.getInstance();
            if (keepSprint != null && keepSprint.isVanillaMode()) {
                return;
            }
        }
        original.call(instance, velocity);
    }

    @WrapOperation(
            method = "knockbackTarget(Lnet/minecraft/entity/Entity;FLnet/minecraft/util/math/Vec3d;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/player/PlayerEntity;setSprinting(Z)V"
            ),
            require = 0
    )
    private void recoin$keepSprintState(PlayerEntity instance, boolean sprinting, Operation<Void> original) {
        if ((Object) this == mc.player) {
            KeepSprint keepSprint = KeepSprint.getInstance();
            if (keepSprint != null && keepSprint.isVanillaMode()) {
                return;
            }
            if (keepSprint != null && keepSprint.isSpookyTimeMode()) {
                original.call(instance, true);
                return;
            }
            original.call(instance, sprinting);
            EventManager.callEvent(new KeepSprintEvent());
            return;
        }
        original.call(instance, sprinting);
    }

    @ModifyExpressionValue(
            method = "attack(Lnet/minecraft/entity/Entity;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;getYaw()F"
            ),
            require = 0
    )
    private float hookFixRotation(float original) {
        return RotationController.INSTANCE.getMoveRotation().getYaw();
    }

    @ModifyExpressionValue(
            method = "travel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/player/PlayerEntity;getRotationVector()Lnet/minecraft/util/math/Vec3d;"
            ),
            require = 0
    )
    public Vec3d travelHook(Vec3d vec3d) {
        if ((Object) this == mc.player) {
            var plan = RotationController.INSTANCE.getCurrentRotationPlan();
            if (PlayerInventoryComponent.canMove && plan != null && plan.isMoveCorrection()) {
                vec3d = RotationController.INSTANCE.getMoveRotation().toVector();
            }
        }
        SwimmingEvent event = new SwimmingEvent(vec3d);
        EventManager.callEvent(event);

        return event.getVector();
    }
}
