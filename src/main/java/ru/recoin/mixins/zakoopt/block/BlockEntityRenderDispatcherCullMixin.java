package ru.recoin.mixins.zakoopt.block;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.mods.zakoopt.block.BlockEntityDistance;

@Mixin(value = BlockEntityRenderManager.class, priority = 500)
public class BlockEntityRenderDispatcherCullMixin {
	@Shadow
	private Vec3d cameraPos;

	@Inject(method = "getRenderState", at = @At("HEAD"), cancellable = true)
	private void zakoopt$earlyCull(CallbackInfoReturnable<BlockEntityRenderState> cir, @Local(argsOnly = true) BlockEntity blockEntity) {
		if (BlockEntityDistance.culledEarly((BlockEntityRenderManager) (Object) this, blockEntity, cameraPos)) {
			cir.setReturnValue(null);
		}
	}
}
