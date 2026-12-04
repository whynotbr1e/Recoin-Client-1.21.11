package ru.recoin.mixins.zakoopt.entity;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.entity.PosePool;

@Mixin(MinecraftClient.class)
public class PosePoolFrameMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void zakoopt$resetPosePool(boolean advanceGameTime, CallbackInfo ci) {
		PosePool.reset();
	}
}
