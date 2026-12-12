package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.implement.events.item.HandAnimationEvent;
import ru.recoin.implement.events.item.HandOffsetEvent;
import ru.recoin.implement.features.modules.render.HandsShader;
import ru.recoin.implement.features.modules.render.HoldMyItems;
import ru.recoin.implement.features.modules.render.holdmyitems.HeldArmRenderer;
import ru.recoin.implement.features.modules.render.SwingAnimations;
import ru.recoin.implement.features.modules.movement.PitBike;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @WrapOperation(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/ItemRenderState;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;III)V"))
    private void recoin$captureItemBounds(net.minecraft.client.render.item.ItemRenderState state, MatrixStack matrices,
            OrderedRenderCommandQueue queue, int light, int overlay, int outline, Operation<Void> original,
            @Local(argsOnly = true) net.minecraft.item.ItemDisplayContext displayContext) {
        ru.recoin.implement.features.modules.render.ViewModel viewModel = ru.recoin.implement.features.modules.render.ViewModel.getInstance();
        net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
        if (viewModel != null && viewModel.isState() && client.player != null
                && (displayContext == net.minecraft.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || displayContext == net.minecraft.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)) {
            boolean right = displayContext == net.minecraft.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            Hand hand = right == (client.player.getMainArm() == Arm.RIGHT) ? Hand.MAIN_HAND : Hand.OFF_HAND;
            viewModel.getHandGeometry().capture(hand, matrices, state.getModelBoundingBox());
        }
        original.call(state, matrices, queue, light, overlay, outline);
    }

    @Inject(
            method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void recoin$renderGlassHandsPre(float tickProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, ClientPlayerEntity player, int light, CallbackInfo ci) {
        PitBike bike = PitBike.getInstance();
        if (bike != null && bike.isHandlebarViewActive()) {
            ci.cancel();
            return;
        }
        HoldMyItems holdMyItems = HoldMyItems.getInstance();
        if (HoldMyItems.enabled()) {
            holdMyItems.getAnimator().beginFrame(player, tickProgress);
        }
        HandsShader handsShader = HandsShader.getInstance();
        if (handsShader != null && handsShader.isState()) {
            handsShader.renderGlassHandsPre();
        }
    }

    @WrapOperation(
            method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V",
                    ordinal = 0
            ),
            require = 0
    )
    private void recoin$cancelCameraPitchSway(MatrixStack matrices, Quaternionfc quaternion, Operation<Void> original) {
    }

    @WrapOperation(
            method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V",
                    ordinal = 1
            ),
            require = 0
    )
    private void recoin$cancelCameraYawSway(MatrixStack matrices, Quaternionfc quaternion, Operation<Void> original) {
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void recoin$renderKnife(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        if (HoldMyItems.enabled()) {
            HoldMyItems.getInstance().getAnimator().observe(item, hand, swingProgress, tickProgress);
        }
        if (hand != Hand.MAIN_HAND || !item.isIn(net.minecraft.registry.tag.ItemTags.SWORDS)) return;
        ru.recoin.implement.features.modules.render.cosmetics.Cosmetics cosmetics = ru.recoin.implement.features.modules.render.cosmetics.Cosmetics.getInstance();
        if (cosmetics == null || !cosmetics.isState() || !cosmetics.getKnivesGroup().isValue()) return;
        if (ru.recoin.implement.features.modules.render.cosmetics.render.KnifeViewRenderer.getInstance()
                .render(cosmetics.getKnifeModel().getSelected(), player, tickProgress, matrices, queue, light)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "renderFirstPersonItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/util/math/MatrixStack;push()V",
                    shift = At.Shift.AFTER
            ),
            require = 0
    )
    private void renderFirstPersonItemHook(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        EventManager.callEvent(new HandOffsetEvent(matrices, item, hand));
    }

    @WrapOperation(method = "renderFirstPersonItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"))
    private void recoin$animateHeldItem(HeldItemRenderer renderer, net.minecraft.entity.LivingEntity player,
                                       ItemStack item, net.minecraft.item.ItemDisplayContext displayContext,
                                       MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                       Operation<Void> original,
                                       @Local(argsOnly = true) Hand hand,
                                       @Local(ordinal = 0, argsOnly = true) float tickProgress,
                                       @Local(ordinal = 2, argsOnly = true) float swingProgress) {
        if (!HoldMyItems.animates(item)) {
            original.call(renderer, player, item, displayContext, matrices, queue, light);
            return;
        }
        matrices.push();
        try {
            HoldMyItems.getInstance().getAnimator().apply(matrices, item, hand, swingProgress, tickProgress);
            if (player instanceof AbstractClientPlayerEntity local && !local.isInvisible()) {
                HeldArmRenderer.render(local, hand, item, matrices, queue, light);
            }
            original.call(renderer, player, item, displayContext, matrices, queue, light);
        } finally {
            matrices.pop();
        }
    }

    @WrapOperation(method = "renderFirstPersonItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/HeldItemRenderer;applyEquipOffset(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/Arm;F)V"))
    private void recoin$holdMyItemsEquip(HeldItemRenderer renderer, MatrixStack matrices, Arm arm,
                                       float equipProgress, Operation<Void> original,
                                       @Local(argsOnly = true) ItemStack item) {
        original.call(renderer, matrices, arm, HoldMyItems.animates(item) ? 0.0F : equipProgress);
    }

    @ModifyExpressionValue(
            method = "updateHeldItems",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;getHandEquippingProgress(F)F"
            ),
            require = 0
    )
    private float recoin$removeCooldownBob(float original) {
        boolean deferred = ru.recoin.core.Main.getInstance().getAttackPerpetrator().getAttackHandler().onHeldItemsUpdate();
        ClientPlayerEntity player = net.minecraft.client.MinecraftClient.getInstance().player;
        if (player != null && HoldMyItems.animates(player.getMainHandStack())) return 1.0F;
        SwingAnimations animations = SwingAnimations.getInstance();
        if (animations != null && animations.isState()) return 1.0F;
        return deferred && player != null && player.getHandEquippingProgress(0.0F) <= 0.0F ? 1.0F : original;
    }

    @ModifyReturnValue(
            method = "shouldSkipHandAnimationOnSwap",
            at = @At("RETURN"),
            require = 0
    )
    private boolean recoin$skipSpuriousEquipAnim(boolean original,
                                                 @Local(ordinal = 0, argsOnly = true) ItemStack from,
                                                 @Local(ordinal = 1, argsOnly = true) ItemStack to) {
        SwingAnimations animations = SwingAnimations.getInstance();
        if (!original
                && animations != null && animations.isState()
                && from != null && to != null
                && from.getItem() == to.getItem()) {
            return true;
        }
        return original;
    }

    @Unique
    private boolean recoin$applyCustomSwing(MatrixStack matrices, ItemStack item, Hand hand, float swingProgress, int armSign, float equipProgress) {
        if (HoldMyItems.animates(item)) return true;
        SwingAnimations animations = SwingAnimations.getInstance();
        if (animations == null || !animations.isState()) {
            return false;
        }
        HandAnimationEvent event = new HandAnimationEvent(matrices, hand, swingProgress, armSign, equipProgress);
        EventManager.callEvent(event);
        return event.isCancelled();
    }

    @WrapOperation(
            method = "renderFirstPersonItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/item/HeldItemRenderer;swingArm(FLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V"
            )
    )
    private void wrapSwingArm(HeldItemRenderer renderer, float swingProgress, MatrixStack matrices, int armSign, Arm arm,
                              Operation<Void> original,
                              @Local(argsOnly = true) ItemStack item,
                              @Local(ordinal = 0, argsOnly = true) Hand hand,
                              @Local(ordinal = 3, argsOnly = true) float equipProgress) {
        if (!recoin$applyCustomSwing(matrices, item, hand, swingProgress, armSign, equipProgress)) {
            original.call(renderer, swingProgress, matrices, armSign, arm);
        }
    }

    @WrapOperation(
            method = "renderFirstPersonItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/entity/state/Lancing;method_75391(FLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V"
            ),
            require = 0
    )
    private void wrapLancingSwing(float swingProgress, MatrixStack matrices, int armSign, Arm arm,
                                  Operation<Void> original,
                                  @Local(argsOnly = true) ItemStack item,
                                  @Local(ordinal = 0, argsOnly = true) Hand hand,
                                  @Local(ordinal = 3, argsOnly = true) float equipProgress) {
        if (!recoin$applyCustomSwing(matrices, item, hand, swingProgress, armSign, equipProgress)) {
            original.call(swingProgress, matrices, armSign, arm);
        }
    }

    @ModifyExpressionValue(method = "applyEatOrDrinkTransformation",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;cos(D)F"))
    private float recoin$noEatBobbing(float original) {
        ru.recoin.implement.features.modules.render.NoEatAnimation module =
                ru.recoin.implement.features.modules.render.NoEatAnimation.getInstance();
        return module != null && module.isState() ? 0.0F : original;
    }
}
