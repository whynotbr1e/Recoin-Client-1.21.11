package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.item.HeldItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.implement.features.modules.render.SeeInvisible;

@Mixin(HeldItemRenderer.class)
public class SeeInvisibleHandsMixin {
    @ModifyExpressionValue(method = {"renderMapInOneHand", "renderMapInBothHands"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;isInvisible()Z"), require = 0)
    private boolean recoin$showMapHands(boolean original) {
        return original && !SeeInvisible.showsSelf();
    }

    @ModifyExpressionValue(method = "renderFirstPersonItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;isInvisible()Z"), require = 0)
    private boolean recoin$showArm(boolean original) {
        return original && !SeeInvisible.showsSelf();
    }
}
