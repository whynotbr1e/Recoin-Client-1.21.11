package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.AutoKeyFinder;

@Mixin(PlayerEntity.class)
public abstract class AutoKeyFinderTravelMixin {
    @Inject(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/PlayerLikeEntity;travel(Lnet/minecraft/util/math/Vec3d;)V", ordinal = 1))
    private void recoin$flightOverride(Vec3d movementInput, CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (self != MinecraftClient.getInstance().player) return;
        AutoKeyFinder module = AutoKeyFinder.getInstance();
        if (module != null) self.setVelocity(module.travelOverride(self.getVelocity()));
    }
}
