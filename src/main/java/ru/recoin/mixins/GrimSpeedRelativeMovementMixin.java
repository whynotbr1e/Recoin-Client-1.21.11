package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.movement.Speed;

@Mixin(Entity.class)
public abstract class GrimSpeedRelativeMovementMixin {
    @Inject(method = "updateVelocity(FLnet/minecraft/util/math/Vec3d;)V", at = @At("TAIL"))
    private void recoin$grim72RelativeMovement(float movementSpeed, Vec3d movementInput, CallbackInfo callbackInfo) {
        if ((Object) this == MinecraftClient.getInstance().player) {
            Speed module = Speed.getInstance();
            if (module != null) module.afterGrim72RelativeMovement();
        }
    }
}
