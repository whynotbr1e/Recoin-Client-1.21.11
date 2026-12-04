package ru.recoin.mixins.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityRestMixin {
	@Shadow
	private int itemAge;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void zakoopt$rest(CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if ((self.age + self.getId()) % 4 != 0 && Features.RESTING_ITEMS.on && self.isOnGround() && !self.isTouchingWater()
				&& self.getVelocity().horizontalLengthSquared() <= 1.0E-5F && self.getEntityWorld() instanceof ClientWorld) {
			if (itemAge != -32768) {
				itemAge++;
			}
			ci.cancel();
		}
	}
}
