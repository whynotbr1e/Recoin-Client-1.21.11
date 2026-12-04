package ru.recoin.mixins;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.accessor.IPitBikeRiderState;

@Mixin(BipedEntityModel.class)
public abstract class PitBikeRiderModelMixin {
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
    private void recoin$bikePose(BipedEntityRenderState state, CallbackInfo ci) {
        if (!(state instanceof IPitBikeRiderState bike) || !bike.recoin$isBikeRider()) return;
        float steering = (float) Math.toRadians(bike.recoin$getBikeSteering());
        float crouch = bike.recoin$getBikeSuspension() * 4.0F;
        body.pitch = 0.24F + crouch;
        body.originZ = -0.6F;
        head.originZ = -0.8F;
        rightArm.pitch = -1.18F + steering * 0.22F - crouch * 0.25F;
        leftArm.pitch = -1.18F - steering * 0.22F - crouch * 0.25F;
        rightArm.yaw = -0.12F + steering * 0.4F;
        leftArm.yaw = 0.12F + steering * 0.4F;
        rightArm.roll = 0.18F;
        leftArm.roll = -0.18F;
        rightArm.originZ = leftArm.originZ = -0.8F;
        rightLeg.pitch = leftLeg.pitch = -0.72F - crouch * 0.3F;
        rightLeg.yaw = -0.16F;
        leftLeg.yaw = 0.16F;
        rightLeg.roll = 0.14F;
        leftLeg.roll = -0.14F;
        rightLeg.originY = leftLeg.originY = 11.7F + crouch;
        rightLeg.originZ = leftLeg.originZ = 0.3F;
    }
}
