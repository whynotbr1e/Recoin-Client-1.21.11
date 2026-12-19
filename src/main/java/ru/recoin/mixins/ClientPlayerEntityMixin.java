package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.entity.player.HungerManager;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.event.EventManager;
import ru.recoin.api.event.types.EventType;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.wardentest.Class_182ebe02;
import ru.recoin.implement.events.block.PushEvent;
import ru.recoin.implement.features.modules.player.NoPush;
import ru.recoin.implement.events.container.CloseScreenEvent;
import ru.recoin.implement.events.item.UsingItemEvent;
import ru.recoin.implement.events.item.ItemSlowdownEvent;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.implement.events.player.MotionEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.PostTickEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.misc.WardenFly;
import ru.recoin.implement.features.modules.movement.AirStuck;
import ru.recoin.implement.features.modules.movement.AutoSprint;
import ru.recoin.implement.features.modules.movement.NoSlow;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin extends AbstractClientPlayerEntity {
    @Unique private boolean recoin$motionGround;
    @Unique private boolean recoin$overrideMotionGround;
    @Unique private float recoin$motionPitch;
    @Unique private boolean recoin$overrideMotionPitch;

    @Shadow
    public abstract float getPitch(float tickDelta);

    @Shadow
    public abstract float getYaw(float tickDelta);

    @Shadow
    public abstract boolean isUsingItem();

    @Final
    @Shadow
    protected MinecraftClient client;

    @Shadow
    protected abstract void autoJump(float dx, float dz);

    @Shadow
    public Input input;

    public ClientPlayerEntityMixin(ClientWorld world, GameProfile profile) {
        super(world, profile);
    }


    @Inject(method = "tick", at = @At("HEAD"))
    public void tick(CallbackInfo info) {
        NoSlow noSlow = NoSlow.getInstance();
        if (noSlow != null) noSlow.funTime.beforeTick(noSlow.isState() && noSlow.itemMode.isSelected("FunTime"));
        AirStuck airStuck = AirStuck.getInstance();
        if (airStuck != null && (Object) this == client.player) airStuck.onTestPreTick();
        if (client.player != null && client.world != null) {
            EventManager.callEvent(TickEvent.INSTANCE);
        }
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;tick()V",
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    public void postTick(CallbackInfo callbackInfo) {
        AirStuck airStuck = AirStuck.getInstance();
        if (airStuck != null && (Object) this == client.player) airStuck.onTestPostPhysics();
        if (client.player != null && client.world != null) {
            EventManager.callEvent(PostTickEvent.INSTANCE);
        }
    }

    @ModifyExpressionValue(
            method = "tickNausea",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screen/Screen;keepOpenThroughPortal()Z"
            ),
            require = 0
    )
    private boolean recoin$keepScreenInPortal(boolean original) {
        ru.recoin.implement.features.modules.player.PortalGui portalGui =
                ru.recoin.implement.features.modules.player.PortalGui.getInstance();
        return original || portalGui != null && portalGui.isState();
    }

    @ModifyExpressionValue(
            method = {"sendMovementPackets", "tick"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;getYaw()F"
            ),
            require = 0
    )
    private float hookSilentRotationYaw(float original) {
        if (Class_182ebe02.字摏.方嫝((ClientPlayerEntity) (Object) this)) return original;
        return RotationController.INSTANCE.getRotation().getYaw();
    }

    @ModifyExpressionValue(
            method = {"sendMovementPackets", "tick"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;getPitch()F"
            ),
            require = 0
    )
    private float hookSilentRotationPitch(float original) {
        if (Class_182ebe02.字摏.方嫝((ClientPlayerEntity) (Object) this)) return original;
        if (recoin$overrideMotionPitch) return recoin$motionPitch;
        return RotationController.INSTANCE.getRotation().getPitch();
    }

    @Inject(method = "closeHandledScreen", at = @At("HEAD"), cancellable = true)
    private void closeHandledScreenHook(CallbackInfo info) {
        CloseScreenEvent event = new CloseScreenEvent(client.currentScreen);
        EventManager.callEvent(event);

        if (event.isCancelled()) {
            info.cancel();
        }
    }

    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void recoin$funTimeBeforeMovement(CallbackInfo ci) {
        if ((Object) this == client.player) RotationController.INSTANCE.beforePlayerMovement();
    }

    @ModifyExpressionValue(
            method = "tickMovement",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z"
            ),
            require = 0
    )
    private boolean usingItemHook(boolean original) {
        if (original) {
            UsingItemEvent event = new UsingItemEvent(EventType.ON);
            EventManager.callEvent(event);

            if (event.isCancelled()) {
                return false;
            }

            if (!AutoSprint.getInstance().ignoresItemUse()) {
                AutoSprint.getInstance().tickStop = 1;
            }
        }

        return original;
    }

    @Redirect(
            method = "applyMovementSpeedFactors",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/math/Vec2f;multiply(F)Lnet/minecraft/util/math/Vec2f;",
                    ordinal = 1
            ),
            require = 0
    )
    private Vec2f noSlowItemSlowdownHook(Vec2f movement, float multiplier) {
        ItemSlowdownEvent slowdownEvent = new ItemSlowdownEvent(multiplier);
        EventManager.callEvent(slowdownEvent);

        if (multiplier == 0.2F
                && slowdownEvent.isCancelled()
                && this.isUsingItem()
                && !this.hasVehicle()) {
            return movement;
        }

        UsingItemEvent event = new UsingItemEvent(EventType.ON);
        EventManager.callEvent(event);

        if (event.isCancelled() && this.isUsingItem() && !this.hasVehicle()) {
            return movement;
        }

        return movement.multiply(this.isUsingItem() && !this.hasVehicle()
                ? slowdownEvent.getMultiplier() : multiplier);
    }

    @ModifyReturnValue(method = "shouldSlowDown", at = @At("RETURN"), require = 0)
    private boolean shouldSlowDownHook(boolean original) {
        NoSlow noSlow = NoSlow.getInstance();
        return noSlow.isState()
                && noSlow.keepsItemSprint()
                && (!noSlow.itemMode.isSelected("Spooky") || noSlow.isSpookyBypass())
                && !noSlow.isSneakInputActive()
                ? false
                : original;
    }

    @WrapOperation(
            method = "canSprint",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/player/HungerManager;getFoodLevel()I"
            ),
            require = 0
    )
    private int canSprintHook(HungerManager instance, Operation<Integer> original) {
        AutoSprint autoSprint = AutoSprint.getInstance();
        return autoSprint.ignoresHunger()
                ? 8
                : original.call(instance);
    }

    @ModifyExpressionValue(
            method = "canSprint(Z)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;hasBlindnessEffect()Z"
            ),
            require = 0
    )
    private boolean recoin$autoSprintIgnoreBlindness(boolean original) {
        return original && !AutoSprint.getInstance().ignoresBlindness();
    }

    @ModifyExpressionValue(
            method = "canStartSprinting()Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;isBlockedFromSprinting()Z"
            ),
            require = 0
    )
    private boolean recoin$autoSprintStartIgnoreItemUse(boolean original) {
        return original && !AutoSprint.getInstance().ignoresItemUse();
    }

    @ModifyExpressionValue(
            method = "canStartSprinting()Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;shouldSlowDown()Z"
            ),
            require = 0
    )
    private boolean recoin$autoSprintIgnoreSneakCrawl(boolean original) {
        return original && !AutoSprint.getInstance().ignoresSneakAndCrawl();
    }

    @ModifyExpressionValue(
            method = "tickMovement()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;isBlockedFromSprinting()Z"
            ),
            require = 0
    )
    private boolean recoin$autoSprintTickIgnoreItemUse(boolean original) {
        return original && !AutoSprint.getInstance().ignoresItemUse();
    }

    @ModifyExpressionValue(
            method = "shouldStopSprinting()Z",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;horizontalCollision:Z"
            ),
            require = 0
    )
    private boolean recoin$autoSprintIgnoreHorizontalCollision(boolean original) {
        return original && !AutoSprint.getInstance().ignoresHorizontalCollision();
    }

    @ModifyExpressionValue(method = "sendMovementPackets", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;isOnGround()Z"))
    private boolean recoin$motionGround(boolean original) {
        return recoin$overrideMotionGround ? recoin$motionGround : original;
    }

    @Inject(method = "sendMovementPackets", at = @At("HEAD"), cancellable = true)
    private void preMotion(CallbackInfo ci) {
        AirStuck airStuck = AirStuck.getInstance();
        if (airStuck != null && (Object) this == client.player) airStuck.resyncTestReleaseInput();
        MotionEvent event = new MotionEvent(getX(), getY(), getZ(), getYaw(1), getPitch(1), isOnGround());
        EventManager.callEvent(event);
        recoin$motionGround = event.isOnGround();
        recoin$overrideMotionGround = !event.isCancelled() && recoin$motionGround != isOnGround();
        recoin$motionPitch = event.getPitch();
        recoin$overrideMotionPitch = !event.isCancelled() && recoin$motionPitch != getPitch(1);

        if (event.isCancelled()) {
            Class_182ebe02.字摏.方嫣();
            ci.cancel();
        } else {
            Class_182ebe02.方彷((ClientPlayerEntity) (Object) this);
        }
    }

    @Inject(
            method = "move",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;move(Lnet/minecraft/entity/MovementType;Lnet/minecraft/util/math/Vec3d;)V"
            ),
            cancellable = true,
            require = 0
    )
    public void onMoveHook(MovementType movementType, Vec3d movement, CallbackInfo ci) {
        MoveEvent event = new MoveEvent(movement);
        EventManager.callEvent(event);

        double oldX = this.getX();
        double oldZ = this.getZ();

        Vec3d appliedMovement = event.getMovement();
        WardenFly warden = WardenFly.getInstance();
        if (warden != null && client.player == (Object) this) {
            appliedMovement = warden.movement(client, appliedMovement);
        }
        NoPush noPush = NoPush.getInstance();
        boolean temporaryNoClip = !this.noClip && client.player == (Object) this
                && noPush != null && noPush.shouldNoClipBlocks();
        if (temporaryNoClip) this.noClip = true;
        try {
            super.move(movementType, appliedMovement);
        } finally {
            if (temporaryNoClip) this.noClip = false;
        }
        this.autoJump((float) (this.getX() - oldX), (float) (this.getZ() - oldZ));

        ci.cancel();
    }

    @Inject(method = "sendMovementPackets", at = @At("RETURN"), cancellable = true)
    private void postMotion(CallbackInfo ci) {
        Class_182ebe02.方彵((ClientPlayerEntity) (Object) this);
        PostMotionEvent postMotionEvent = new PostMotionEvent();
        recoin$overrideMotionGround = false;
        recoin$overrideMotionPitch = false;
        EventManager.callEvent(postMotionEvent);
        PlayerInventoryComponent.postMotion();

        if (postMotionEvent.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "pushOutOfBlocks", at = @At("HEAD"), cancellable = true, require = 0)
    public void pushOutOfBlocks(double x, double z, CallbackInfo ci) {
        PushEvent event = new PushEvent(PushEvent.Type.BLOCK);
        EventManager.callEvent(event);

        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "shouldStopSprinting", at = @At("HEAD"), cancellable = true)
    private void stopTestSprint(CallbackInfoReturnable<Boolean> cir) {
        AirStuck airStuck = AirStuck.getInstance();
        if ((airStuck != null && airStuck.shouldSuppressSprint())
                || ru.recoin.core.Main.getInstance().getAttackPerpetrator().getAttackHandler().isSprintHoldActive()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void recoin$playerTickEnd(CallbackInfo ci) {
        NoSlow noSlow = NoSlow.getInstance();
        if (noSlow != null) noSlow.funTime.afterMovement();
        if (client.player != null && client.world != null) {
            EventManager.callEvent(new ru.recoin.implement.events.player.PlayerTickEndEvent());
        }
    }

    @Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
    private void blockTestSprint(CallbackInfoReturnable<Boolean> cir) {
        AirStuck airStuck = AirStuck.getInstance();
        if ((airStuck != null && airStuck.shouldSuppressSprint())
                || ru.recoin.core.Main.getInstance().getAttackPerpetrator().getAttackHandler().isSprintHoldActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "shouldStopSprinting",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z"
            ),
            cancellable = true,
            require = 0
    )
    public void shouldStopSprintingHook(CallbackInfoReturnable<Boolean> cir) {
        NoSlow noSlow = NoSlow.getInstance();
        if (noSlow.isState()
                && noSlow.keepsItemSprint()
                && (!noSlow.itemMode.isSelected("Spooky") || noSlow.isSpookyBypass())
                && !noSlow.isSneakInputActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "canStartSprinting",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z"
            ),
            cancellable = true,
            require = 0
    )
    public void canStartSprintingHook(CallbackInfoReturnable<Boolean> cir) {
        NoSlow noSlow = NoSlow.getInstance();
        if (noSlow.isState()
                && noSlow.keepsItemSprint()
                && (!noSlow.itemMode.isSelected("Spooky") || noSlow.isSpookyBypass())
                && !noSlow.isSneakInputActive()) {
            cir.setReturnValue(true);
        }
    }
}
