package ru.recoin.mixins;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.features.modules.render.NoRender;

@Mixin(BlockEntityRenderManager.class)
public class SculkBlockEntityRendererMixin {
    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void recoin$hideBlockEntity(BlockEntity entity, CallbackInfoReturnable<BlockEntityRenderer<?, ?>> cir) {
        var module = NoRender.getInstance();
        if (module != null && (module.hidesSculk(entity.getCachedState().getBlock())
                || entity instanceof SignBlockEntity && module.hidesSigns())) cir.setReturnValue(null);
    }
}
