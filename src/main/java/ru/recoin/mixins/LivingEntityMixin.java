package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.event.EventManager;
import ru.recoin.implement.events.block.PushEvent;
import ru.recoin.implement.events.item.SwingDurationEvent;
import ru.recoin.implement.events.player.JumpEvent;
import ru.recoin.implement.events.player.GlidingVelocityEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.render.NoRender;
import ru.recoin.implement.features.modules.render.SwingAnimations;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow public abstract boolean hasStatusEffect(RegistryEntry<StatusEffect> effect);

    @Shadow @Nullable public abstract StatusEffectInstance getStatusEffect(RegistryEntry<StatusEffect> effect);

    @Shadow public float bodyYaw;

    @Unique private final MinecraftClient client = MinecraftClient.getInstance();

    @Inject(method = "pushAwayFrom", at = @At("HEAD"), cancellable = true)
    private void recoin$cancelFakePlayerPush(Entity entity, CallbackInfo ci) {
        if (entity != null && entity.getId() == 1337228) {
            ci.cancel();
        } else if (((Entity) (Object) this).getId() == 1337228) {
            ci.cancel();
        }
    }

    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    public void isPushable(CallbackInfoReturnable<Boolean> infoReturnable) {
        if (((Entity) (Object) this).getId() == 1337228) {
            infoReturnable.setReturnValue(false);
            return;
        }
        if (!EventManager.hasSubscribers(PushEvent.class)) return;
        PushEvent event = new PushEvent(PushEvent.Type.COLLISION);
        EventManager.callEvent(event);
        if (event.isCancelled()) infoReturnable.setReturnValue(false);
    }

    @ModifyReturnValue(method = "hasStatusEffect", at = @At("RETURN"))
    private boolean recoin$disableDarknessEffect(boolean original, RegistryEntry<StatusEffect> effect) {
        return original && recoin$hidesDarkness(effect) ? false : original;
    }

    @Unique
    private boolean recoin$hidesDarkness(RegistryEntry<StatusEffect> effect) {
        if ((Object) this != client.player || !effect.matches(StatusEffects.DARKNESS)) return false;
        NoRender noRender = NoRender.getInstance();
        return noRender.isState() && noRender.modeSetting.isSelected("Warden Darkness");
    }

    @ModifyReturnValue(method = "getStatusEffect", at = @At("RETURN"))
    private StatusEffectInstance recoin$hideDarknessStatus(StatusEffectInstance original, RegistryEntry<StatusEffect> effect) {
        return original != null && recoin$hidesDarkness(effect) ? null : original;
    }

    @Inject(method = "jump", at = @At("HEAD"), cancellable = true)
    private void jump(CallbackInfo info) {
        if ((Object) this instanceof ClientPlayerEntity player) {
            var delay = ru.recoin.implement.features.modules.player.NoDelay.getInstance();
            if (player == client.player && delay != null && delay.controlsJump() && !delay.jumpReady()) {
                info.cancel();
                return;
            }
            JumpEvent event = new JumpEvent(player);
            EventManager.callEvent(event);
            if (event.isCancelled()) info.cancel();
        }
    }

    @ModifyExpressionValue(method = "tickMovement", at = @At(value = "FIELD",
            target = "Lnet/minecraft/entity/LivingEntity;jumpingCooldown:I", opcode = org.objectweb.asm.Opcodes.GETFIELD, ordinal = 2))
    private int recoin$timedJumpCooldown(int cooldown) {
        if ((Object) this != client.player) return cooldown;
        var delay = ru.recoin.implement.features.modules.player.NoDelay.getInstance();
        return delay != null && delay.controlsJump() ? (delay.jumpReady() ? 0 : 1) : cooldown;
    }

    @Inject(method = "jump", at = @At(value = "FIELD",
            target = "Lnet/minecraft/entity/LivingEntity;velocityDirty:Z", opcode = org.objectweb.asm.Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void recoin$recordJump(CallbackInfo ci) {
        if ((Object) this != client.player) return;
        var delay = ru.recoin.implement.features.modules.player.NoDelay.getInstance();
        if (delay != null && delay.controlsJump()) delay.recordJump();
    }

    @ModifyExpressionValue(method = "jump", at = @At(value = "NEW", target = "(DDD)Lnet/minecraft/util/math/Vec3d;"))
    private Vec3d hookFixRotation(Vec3d original) {
        if ((Object) this != client.player) {
            return original;
        }
        float yaw = RotationController.INSTANCE.getMoveRotation().getYaw() * 0.017453292F;
        return new Vec3d(-MathHelper.sin(yaw) * 0.2F, 0.0, MathHelper.cos(yaw) * 0.2F);
    }


    @ModifyExpressionValue(method = "calcGlidingVelocity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;getPitch()F"))
    private float hookModifyFallFlyingPitch(float original) {
        if ((Object) this != client.player) {
            return original;
        }
        return RotationController.INSTANCE.getMoveRotation().getPitch();
    }

    @ModifyExpressionValue(method = "calcGlidingVelocity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;getRotationVector()Lnet/minecraft/util/math/Vec3d;"))
    private Vec3d hookModifyFallFlyingRotationVector(Vec3d original) {
        if ((Object) this != client.player) {
            return original;
        }
        return RotationController.INSTANCE.getMoveRotation().toVector();
    }

    @Inject(method = "calcGlidingVelocity", at = @At("RETURN"), cancellable = true)
    private void recoin$grimGlideVelocity(CallbackInfoReturnable<Vec3d> cir) {
        if ((Object) this != client.player) return;
        GlidingVelocityEvent event = new GlidingVelocityEvent(cir.getReturnValue());
        EventManager.callEvent(event);
        cir.setReturnValue(event.getVelocity());
    }

    @Inject(method = "getHandSwingDuration", at = @At("HEAD"), cancellable = true)
    private void swingProgressHook(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this != client.player) {
            return;
        }

        SwingAnimations animations = SwingAnimations.getInstance();
        if (animations == null || !animations.isState()) {
            return;
        }

        SwingDurationEvent event = new SwingDurationEvent();
        EventManager.callEvent(event);

        if (event.isCancelled() && event.getTicks() >= 0) {
            cir.setReturnValue(event.getTicks());
        } else if (event.isCancelled()) {
            float animation = event.getAnimation();
            if (StatusEffectUtil.hasHaste(client.player)) animation *= (6 - (1 + StatusEffectUtil.getHasteAmplifier(client.player)));
            else animation *= (hasStatusEffect(StatusEffects.MINING_FATIGUE) ? 6 + (1 + getStatusEffect(StatusEffects.MINING_FATIGUE).getAmplifier()) * 2 : 6);
            cir.setReturnValue((int) animation);
        }
    }

    @ModifyExpressionValue(method = "turnHead", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;wrapDegrees(F)F", ordinal = 1))
    private float wrapDegreesHook(float original) {
        if ((Object) this == client.player) {
            return MathHelper.wrapDegrees(RotationController.INSTANCE.getRotation().getYaw() - bodyYaw);
        }
        return original;
    }
}
