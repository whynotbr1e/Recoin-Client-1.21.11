package ru.recoin.mixins;

import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.player.PotionSplashEvent;

@Mixin(PotionEntity.class)
public abstract class PotionEntityMixin implements QuickImports {
    @Inject(method = "onCollision", at = @At("HEAD"))
    private void recoin$onPotionCollision(HitResult hitResult, CallbackInfo ci) {
        PotionEntity potion = (PotionEntity) (Object) this;
        if (mc.player == null) {
            return;
        }

        ItemStack stack = potion.getStack().copy();
        Vec3d impactPos = potion.getEntityPos();
        EventManager.callEvent(new PotionSplashEvent(potion, stack, impactPos, hitResult));
    }
}
