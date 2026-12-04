package ru.recoin.mixins;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.world.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.features.modules.player.NoPush;

@Mixin(WorldBorder.class)
public class WorldBorderMixin {
    @Inject(method = "canCollide", at = @At("HEAD"), cancellable = true)
    private void recoin$ignoreWorldBorderCollision(Entity entity, Box box, CallbackInfoReturnable<Boolean> cir) {
        NoPush noPush = NoPush.getInstance();
        if (noPush != null && noPush.shouldIgnoreBorder()) {
            cir.setReturnValue(false);
        }
    }
}
