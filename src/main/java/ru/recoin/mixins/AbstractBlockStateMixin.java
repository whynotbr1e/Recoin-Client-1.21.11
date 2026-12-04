package ru.recoin.mixins;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCollisionHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.player.PlayerCollisionEvent;

@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class AbstractBlockStateMixin implements QuickImports {

    @Shadow
    public abstract Block getBlock();

    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getRenderType", at = @At("RETURN"))
    private net.minecraft.block.BlockRenderType recoin$hideSculk(net.minecraft.block.BlockRenderType original) {
        Block block = getBlock();
        if (!(block instanceof net.minecraft.block.SculkVeinBlock)
                && !(block instanceof net.minecraft.block.SculkShriekerBlock)
                && !(block instanceof net.minecraft.block.SculkSensorBlock)) return original;
        var noRender = ru.recoin.implement.features.modules.render.NoRender.getInstance();
        return noRender != null && noRender.hidesSculk(block) ? net.minecraft.block.BlockRenderType.INVISIBLE : original;
    }

    @Inject(
            method = "onEntityCollision",
            at = @At("HEAD"),
            cancellable = true
    )
    public void onEntityCollision(
            World world,
            BlockPos pos,
            Entity entity,
            EntityCollisionHandler handler,
            boolean bl,
            CallbackInfo ci
    ) {
        if (entity != mc.player || !EventManager.hasSubscribers(PlayerCollisionEvent.class)) {
            return;
        }

        PlayerCollisionEvent event = new PlayerCollisionEvent(this.getBlock());
        EventManager.callEvent(event);

        if (event.isCancelled()) {
            ci.cancel();
        }
    }
}
