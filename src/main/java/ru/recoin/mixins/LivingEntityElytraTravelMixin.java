package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.recoin.implement.features.modules.movement.Speed;

@Mixin(value = LivingEntity.class, priority = 950)
public class LivingEntityElytraTravelMixin {
    @Redirect(
            method = "travel",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/LivingEntity;isGliding()Z"
            ),
            require = 0
    )
    private boolean recoin$redirectIsGliding(LivingEntity self) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.player != (Object) self) {
            return self.isGliding();
        }
        Speed speed = Speed.getInstance();
        return speed != null && speed.isFunTimeElytraMode() || self.isGliding();
    }
}
