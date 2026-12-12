package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.navigation.FreeLookStorage;
import ru.recoin.common.util.wardentest.Class_182ebe02;
import ru.recoin.implement.events.render.CameraEvent;
import ru.recoin.implement.events.render.CameraPositionEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.movement.Speed;
import ru.recoin.implement.features.modules.movement.PitBike;
import ru.recoin.implement.features.modules.movement.pitbike.PitBikeEntity;
import ru.recoin.implement.features.modules.player.KTLeave;
import net.minecraft.util.math.MathHelper;

@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    private Vec3d pos;

    @Shadow
    @Final
    private BlockPos.Mutable blockPos;

    @Shadow
    public abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void moveBy(float f, float g, float h);

    @Shadow
    protected abstract float clipToSpace(float f);

    @Shadow
    private float yaw;

    @Shadow
    private float pitch;

    @Shadow
    protected abstract void setPos(Vec3d pos);

    @Shadow
    private boolean thirdPerson;

    @Unique
    private boolean recoin$lastInverseView;

    @Unique
    private int recoin$rotationCall;

    @Inject(method = "update", at = @At("HEAD"))
    private void recoin$resetRotationCall(World world, Entity focusedEntity, boolean thirdPerson,
                                         boolean inverseView, float tickDelta, CallbackInfo ci) {
        recoin$rotationCall = 0;
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void recoin$ktLeaveCamera(World world, Entity focusedEntity, boolean thirdPerson,
                                      boolean inverseView, float tickDelta, CallbackInfo ci) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (thirdPerson || player == null || focusedEntity != player) return;
        Vec3d anchor = KTLeave.getCameraAnchor();
        if (anchor != null) setPos(anchor);
        if (KTLeave.controlsCamera(player)) {
            setRotation(Class_182ebe02.方律(tickDelta), Class_182ebe02.方径(tickDelta));
        }
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void recoin$bikeHandlebarCamera(World world, Entity focusedEntity, boolean thirdPerson,
                                           boolean inverseView, float tickDelta, CallbackInfo ci) {
        PitBike module = PitBike.getInstance();
        MinecraftClient client = MinecraftClient.getInstance();
        if (thirdPerson || focusedEntity != client.player || module == null
                || !(focusedEntity.getVehicle() instanceof PitBikeEntity bike)) return;
        if (bike.model().car()) {
            if (!bike.onHood()) {
                Vec3d eye = new Vec3d(.41, bike.model().roof - .22 - bike.getSuspension(tickDelta), -.15)
                        .rotateY((float) Math.toRadians(-bike.getLerpedYaw(tickDelta)));
                setPos(bike.getLerpedPos(tickDelta).add(eye));
            }
            return;
        }
        if (!module.isHandlebarViewActive()) return;
        float tilt = bike.getWheelieAngle(tickDelta) + bike.getTerrainPitch(tickDelta);
        Vec3d eye = new Vec3d(0, 1.64, -0.30)
                .rotateZ((float) Math.toRadians(-bike.getLeanAngle(tickDelta)))
                .subtract(0, 0.34, -0.70)
                .rotateX((float) Math.toRadians(tilt)).add(0, 0.34, -0.70)
                .add(0, -bike.getSuspension(tickDelta), 0)
                .rotateY((float) Math.toRadians(-bike.getLerpedYaw(tickDelta)));
        double speed = bike.getVelocity().horizontalLength();
        double amount = module.getCameraShake() * Math.min(1, speed / 0.5) * (bike.isOnGround() ? 1 : 0.12);
        double phase = (bike.age + tickDelta) * 1.9;
        setPos(bike.getLerpedPos(tickDelta).add(eye)
                .add(Math.sin(phase * 0.83) * 0.009 * amount, Math.sin(phase) * 0.012 * amount, 0));
        setRotation(yaw + (float) (Math.sin(phase * 0.7) * 0.22 * amount),
                MathHelper.clamp(pitch - tilt + (float) (Math.sin(phase) * 0.30 * amount), -90, 90));
    }

    @ModifyArgs(
            method = "update",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"),
            require = 0
    )
    private void recoin$applyAuraCameraRotation(Args args) {
        Aura aura = Aura.getInstance();
        MinecraftClient client = MinecraftClient.getInstance();
        if (FreeLookStorage.isActive() && client.player != null) {
            boolean inverse = recoin$rotationCall++ > 0;
            args.set(0, FreeLookStorage.getFreeYaw() + (inverse ? 180.0F : 0.0F));
            args.set(1, inverse ? -FreeLookStorage.getFreePitch() : FreeLookStorage.getFreePitch());
            return;
        }
        if (aura == null || client.player == null) return;

        if (aura.isRenderCameraRotationActive()) {
            Angle angle = aura.getRenderCameraRotation(
                    client.getRenderTickCounter().getTickProgress(false));
            args.set(0, angle.getYaw());
            args.set(1, angle.getPitch());
        }
    }

    @Inject(
            method = "update",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/Camera;setPos(DDD)V",
                    shift = At.Shift.AFTER
            ),
            cancellable = true
    )
    private void updateHook(
            World world,
            Entity focusedEntity,
            boolean thirdPerson,
            boolean inverseView,
            float tickDelta,
            CallbackInfo ci
    ) {
        if (!EventManager.hasSubscribers(CameraEvent.class)) return;
        CameraEvent event = new CameraEvent(false, 4, new Angle(yaw, pitch), false);
        EventManager.callEvent(event);

        Angle angle = event.getAngle();
        if (thirdPerson) recoin$lastInverseView = inverseView;
        boolean transition = !thirdPerson && event.isForceThirdPerson();

        if (event.isCancelled()
                && angle != null
                && focusedEntity instanceof ClientPlayerEntity player
                && !player.isSleeping()
                && (thirdPerson || transition)) {

            boolean inverse = thirdPerson ? inverseView : recoin$lastInverseView;
            float fixedPitch = inverse ? -angle.getPitch() : angle.getPitch();
            float fixedYaw = angle.getYaw() - (inverse ? 180 : 0);
            float distance = event.getDistance();

            if (transition) this.thirdPerson = true;
            setRotation(fixedYaw, fixedPitch);
            moveBy(event.isCameraClip() ? -distance : -clipToSpace(distance), 0.0F, 0.0F);

            ci.cancel();
        }
    }

    @Inject(
            method = "setPos(Lnet/minecraft/util/math/Vec3d;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void posHook(Vec3d pos, CallbackInfo ci) {
        if (!EventManager.hasSubscribers(CameraPositionEvent.class)) {
            this.pos = pos;
            blockPos.set(pos.x, pos.y, pos.z);
            ci.cancel();
            return;
        }
        CameraPositionEvent event = new CameraPositionEvent(pos);
        EventManager.callEvent(event);

        this.pos = pos = event.getPos();
        blockPos.set(pos.x, pos.y, pos.z);

        ci.cancel();
    }

    @ModifyExpressionValue(
            method = "updateEyeHeight",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;getStandingEyeHeight()F"
            ),
            require = 0
    )
    private float recoin$useStandingCameraHeightForFunTimeElytra(float original) {
        MinecraftClient client = MinecraftClient.getInstance();
        Speed speed = Speed.getInstance();
        return speed != null && speed.isFunTimeElytraMode()
                && client.player != null && client.player == client.getCameraEntity()
                ? 1.62F
                : original;
    }
}
