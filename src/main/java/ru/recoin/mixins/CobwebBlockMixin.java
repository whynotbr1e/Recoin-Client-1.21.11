package ru.recoin.mixins;

import net.minecraft.block.CobwebBlock;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCollisionHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.movement.NoWeb;

@Mixin(CobwebBlock.class)
public abstract class CobwebBlockMixin implements QuickImports {
    @Inject(method = "onEntityCollision", at = @At("HEAD"), cancellable = true)
    private void recoin$reallyworldGrimBypass(BlockState state, World world, BlockPos pos, Entity entity,
                                             EntityCollisionHandler collisionHandler, boolean moved, CallbackInfo ci) {
        if (entity != mc.player) return;
        NoWeb noWeb = NoWeb.getInstance();
        if (noWeb != null && noWeb.shouldBypassCobwebCollision()) {
            ci.cancel();
            noWeb.onCobwebCollision(pos);
        }
    }
}
