package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.model.Model;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.accessor.ICustomPlayerModelState;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.render.EntityColorEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.render.EntityESP;
import ru.recoin.implement.features.modules.render.KillEffect;
import ru.recoin.implement.features.modules.render.ShaderESP;
import ru.recoin.implement.features.modules.render.TargetESP;
import ru.recoin.implement.features.modules.render.Trails;
import ru.recoin.implement.features.modules.render.custommodels.CustomPlayerModelRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin implements QuickImports {
    @Unique private static final RenderStateDataKey<Boolean> RECOIN_KILL_EFFECT_MODEL =
            RenderStateDataKey.create(() -> "recoin:kill_effect_model");
    @Unique
    private LivingEntity recoin$rotationEntity;
    @Unique
    private int recoin$bodyYawTick = Integer.MIN_VALUE;
    @Unique
    private float recoin$bodyYaw;
    @Unique
    private float recoin$previousBodyYaw;
    @Unique
    private long recoin$rotationReleaseStarted = -1L;
    @Unique
    private float recoin$lastVisualHeadYaw;
    @Unique
    private float recoin$lastVisualBodyYaw;
    @Unique
    private float recoin$lastVisualPitch;
    @Unique
    private long recoin$lastVisualRotationNanos = -1L;

    @Shadow
    protected EntityModel<? super LivingEntityRenderState> model;

    @Shadow
    @Nullable
    protected abstract RenderLayer getRenderLayer(
            LivingEntityRenderState state,
            boolean showBody,
            boolean translucent,
            boolean showOutline
    );

    @Shadow
    public abstract Identifier getTexture(LivingEntityRenderState state);

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void recoin$hideModelReplacedByKillEffect(LivingEntityRenderState state, MatrixStack matrices,
                    OrderedRenderCommandQueue queue, net.minecraft.client.render.state.CameraRenderState camera, CallbackInfo ci) {
        if (Boolean.TRUE.equals(state.getData(RECOIN_KILL_EFFECT_MODEL))) ci.cancel();
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/EntityModel;setAngles(Ljava/lang/Object;)V", shift = At.Shift.AFTER))
    private void recoin$captureTrailAnchor(LivingEntityRenderState state, MatrixStack matrices,
                                           OrderedRenderCommandQueue queue, CameraRenderState camera, CallbackInfo ci) {
        if (state instanceof PlayerEntityRenderState playerState && (EntityModel<?>) model instanceof PlayerEntityModel playerModel) {
            Trails trails = Trails.getInstance();
            if (trails != null && trails.isState()) trails.captureAnchor(playerState, playerModel, matrices, camera);
        }
    }

    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z", at = @At("RETURN"), require = 0)
    private boolean recoin$hideVanillaPlayerLabels(boolean original, LivingEntity entity, double squaredDistanceToCamera) {
        if (!original) return false;
        EntityESP entityESP = EntityESP.getInstance();
        return entityESP == null || !entityESP.rendersNametag(entity);
    }

    @Redirect(
            method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/entity/LivingEntityRenderer;getRenderLayer(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/render/RenderLayer;"
            ),
            require = 0
    )
    private RenderLayer renderHook(
            LivingEntityRenderer instance,
            LivingEntityRenderState state,
            boolean showBody,
            boolean translucent,
            boolean showOutline
    ) {
        if (!translucent && state.invisible && EventManager.hasSubscribers(EntityColorEvent.class)) {
            EntityColorEvent event = new EntityColorEvent(-1, state);
            EventManager.callEvent(event);

            if (event.isCancelled()) {
                translucent = true;
            }
        }

        return this.getRenderLayer(state, showBody, translucent, showOutline);
    }

    @ModifyArg(
            method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"
            ),
            index = 6,
            require = 0
    )
    private int recoin$modifyTintedColor(int color, @Local(argsOnly = true) LivingEntityRenderState renderState) {
        if (!EventManager.hasSubscribers(EntityColorEvent.class)) return color;
        EntityColorEvent event = new EntityColorEvent(color, renderState);
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            return event.getColor();
        }
        return color;
    }

    @WrapOperation(
            method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"
            ),
            require = 0
    )
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void recoin$renderCustomPlayerModel(
            OrderedRenderCommandQueue queue,
            Model model,
            Object submittedState,
            MatrixStack matrices,
            RenderLayer renderLayer,
            int light,
            int overlay,
            int color,
            Sprite sprite,
            int outlineColor,
            ModelCommandRenderer.CrumblingOverlayCommand crumblingOverlay,
            Operation<Void> original
    ) {
        if (submittedState instanceof PlayerEntityRenderState playerState
                && submittedState instanceof ICustomPlayerModelState customState
                && customState.recoin$hasCustomModel()
                && model instanceof PlayerEntityModel playerModel) {
            playerModel.setAngles(playerState);
            if (CustomPlayerModelRenderer.render(
                    customState.recoin$getCustomModel(),
                    playerModel,
                    playerState,
                    matrices,
                    queue,
                    light,
                    overlay,
                    color,
                    outlineColor
            )) {
                return;
            }
        }
        original.call(queue, model, submittedState, matrices, renderLayer, light, overlay, color, sprite, outlineColor, crumblingOverlay);
    }

    @Inject(
            method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"),
            require = 0
    )
    private void recoin$trackEntity(LivingEntity entity, LivingEntityRenderState state, float delta, CallbackInfo ci) {
        recoin$applyVisualRotation(entity, state, delta);
        KillEffect killEffect = KillEffect.getInstance();
        state.setData(RECOIN_KILL_EFFECT_MODEL, killEffect != null && killEffect.replacesModel(entity) ? Boolean.TRUE : null);
        ShaderESP shader = ShaderESP.getInstance();
        if (shader != null && shader.shouldHighlight(entity)) {
            state.outlineColor = shader.getOutlineColor(entity);
        }
        ru.recoin.implement.features.modules.render.PlayerGlass glass =
                ru.recoin.implement.features.modules.render.PlayerGlass.getInstance();
        if (glass != null && glass.shouldGlass(entity)) {
            state.outlineColor = glass.getMarkerColor();
        }
    }

    @Unique
    private void recoin$applyVisualRotation(LivingEntity entity, LivingEntityRenderState state, float tickDelta) {
        RotationController controller = RotationController.INSTANCE;
        if (entity != mc.player) {
            return;
        }

        if (entity.getControllingVehicle() != null) {
            recoin$resetVisualRotation();
            return;
        }

        if (controller.getCurrentAngle() == null) {
            recoin$releaseVisualRotation(entity, state);
            return;
        }

        recoin$rotationReleaseStarted = -1L;

        float rotationYaw = controller.getRotation().getYaw();
        if (recoin$rotationEntity != entity) {
            recoin$rotationEntity = entity;
            recoin$bodyYaw = entity.bodyYaw;
            recoin$previousBodyYaw = entity.lastBodyYaw;
            recoin$bodyYawTick = Integer.MIN_VALUE;
            recoin$lastVisualHeadYaw = entity.headYaw;
            recoin$lastVisualBodyYaw = entity.bodyYaw;
            recoin$lastVisualPitch = entity.getPitch();
            recoin$lastVisualRotationNanos = System.nanoTime();
        }

        if (recoin$bodyYawTick != entity.age) {
            recoin$previousBodyYaw = recoin$bodyYaw;
            recoin$bodyYaw = recoin$computeBodyYaw(entity, rotationYaw);
            recoin$bodyYawTick = entity.age;
        }

        float targetHeadYaw = MathHelper.lerpAngleDegrees(
                tickDelta,
                controller.getPreviousRotation().getYaw(),
                rotationYaw
        );
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, recoin$previousBodyYaw, recoin$bodyYaw);
        float targetPitch = MathHelper.lerp(
                tickDelta,
                controller.getPreviousRotation().getPitch(),
                controller.getRotation().getPitch()
        );
        ru.recoin.implement.features.modules.combat.Aura funTimeAura = ru.recoin.implement.features.modules.combat.Aura.getInstance();
        if (funTimeAura != null && funTimeAura.isState() && funTimeAura.getAimMode().isSelected("FunTime")
                && mc.getNetworkHandler() != null) {
            var look = ((ru.recoin.api.accessor.FunTimeLookAccess) mc.getNetworkHandler().getConnection()).recoin$funTimeLook(System.nanoTime());
            if (look != null) {
                targetHeadYaw = look.yaw();
                targetPitch = look.pitch();
            }
        }

        float headYaw = targetHeadYaw;
        float visualPitch = targetPitch;

        state.bodyYaw = bodyYaw;
        state.relativeHeadYaw = MathHelper.wrapDegrees(headYaw - bodyYaw);
        state.pitch = visualPitch;

        recoin$lastVisualHeadYaw = headYaw;
        recoin$lastVisualBodyYaw = bodyYaw;
        recoin$lastVisualPitch = state.pitch;
    }

    @Unique
    private void recoin$releaseVisualRotation(LivingEntity entity, LivingEntityRenderState state) {
        if (recoin$rotationEntity != entity) {
            recoin$resetVisualRotation();
            return;
        }

        long now = System.nanoTime();
        if (recoin$rotationReleaseStarted < 0L) {
            recoin$rotationReleaseStarted = now;
        }

        float progress = MathHelper.clamp(
                (now - recoin$rotationReleaseStarted) / 180_000_000.0F,
                0.0F,
                1.0F
        );
        float eased = progress * progress * (3.0F - 2.0F * progress);
        if (progress >= 1.0F) {
            recoin$resetVisualRotation();
            return;
        }

        float vanillaBodyYaw = state.bodyYaw;
        float vanillaHeadYaw = vanillaBodyYaw + state.relativeHeadYaw;
        float bodyYaw = MathHelper.lerpAngleDegrees(eased, recoin$lastVisualBodyYaw, vanillaBodyYaw);
        float headYaw = MathHelper.lerpAngleDegrees(eased, recoin$lastVisualHeadYaw, vanillaHeadYaw);

        state.bodyYaw = bodyYaw;
        state.relativeHeadYaw = MathHelper.wrapDegrees(headYaw - bodyYaw);
        state.pitch = MathHelper.lerp(eased, recoin$lastVisualPitch, state.pitch);
    }

    @Unique
    private void recoin$resetVisualRotation() {
        recoin$rotationEntity = null;
        recoin$bodyYawTick = Integer.MIN_VALUE;
        recoin$rotationReleaseStarted = -1L;
        recoin$lastVisualRotationNanos = -1L;
    }

    @Unique
    private float recoin$computeBodyYaw(LivingEntity entity, float rotationYaw) {
        double x = entity.getX() - entity.lastX;
        double z = entity.getZ() - entity.lastZ;
        float offset = recoin$bodyYaw;

        if (x * x + z * z > 0.0025000002F) {
            offset = (float) (MathHelper.atan2(z, x) * 57.295776F - 90.0F);
        }
        if (entity.handSwingProgress > 0.0F) {
            offset = rotationYaw;
        }

        float deltaBodyYaw = MathHelper.clamp(
                MathHelper.wrapDegrees(rotationYaw - (recoin$bodyYaw
                        + MathHelper.wrapDegrees(offset - recoin$bodyYaw) * 0.3F)),
                -45.0F,
                75.0F
        );
        return (deltaBodyYaw > 50.0F ? deltaBodyYaw * 0.2F : 0.0F) + rotationYaw - deltaBodyYaw;
    }
}
