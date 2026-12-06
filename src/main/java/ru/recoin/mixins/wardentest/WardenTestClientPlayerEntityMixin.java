package ru.recoin.mixins.wardentest;

import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.wardentest.Class_182ebe02;

@Mixin(value = ClientPlayerEntity.class, priority = 1200)
public abstract class WardenTestClientPlayerEntityMixin {
   @Inject(method = "tickMovement", at = @At("HEAD"))
   private void recoin$wardenLookPhysics(CallbackInfo ci) {
      Class_182ebe02.方彶((ClientPlayerEntity) (Object) this);
   }

   @Inject(method = "tickMovement", at = @At("RETURN"))
   private void recoin$wardenRestoreLook(CallbackInfo ci) {
      Class_182ebe02.方彴();
   }

   @Inject(
      method = "tickMovement",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/input/Input;tick()V",
         shift = At.Shift.AFTER
      )
   )
   private void recoin$wardenLookInput(CallbackInfo ci) {
      Class_182ebe02.方待((ClientPlayerEntity) (Object) this);
   }

   @Inject(method = "tickMovementInput", at = @At("RETURN"))
   private void recoin$wardenMovementInput(CallbackInfo ci) {
      Class_182ebe02.方役((ClientPlayerEntity) (Object) this);
   }
}
