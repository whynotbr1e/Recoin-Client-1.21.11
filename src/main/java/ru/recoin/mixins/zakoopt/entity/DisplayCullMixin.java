package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DisplayEntity.class)
public abstract class DisplayCullMixin {
	@Shadow
	private boolean tooSmallToRender;

	@Inject(method = "shouldRender()Z", at = @At("HEAD"), cancellable = true)
	private void zakoopt$cull(CallbackInfoReturnable<Boolean> cir) {
		if (tooSmallToRender && Features.DISPLAY_CULL.on) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = {"getVisibilityBoundingBox", "getInterpolatedBoundingBox"}, at = @At("HEAD"), cancellable = true)
	private void zakoopt$box(CallbackInfoReturnable<Box> cir) {
		if (tooSmallToRender && Features.DISPLAY_CULL.on) {
			DisplayEntity self = (DisplayEntity) (Object) this;
			cir.setReturnValue(new Box(self.getX() - 4, self.getY() - 4, self.getZ() - 4, self.getX() + 4, self.getY() + 4, self.getZ() + 4));
		}
	}
}
