package ru.recoin.mixins.zakoopt.bench;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.bench.Bench;
import ru.recoin.api.mods.zakoopt.bench.MonitorScreen;
import ru.recoin.api.mods.zakoopt.ZakoOptConfig;

@Mixin(MinecraftClient.class)
public class MinecraftFrameMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void zakoopt$frame(boolean advanceGameTime, CallbackInfo ci) {
		if (((MinecraftClient) (Object) this).world != null) ZakoOptConfig.ensureLoaded();
		Bench.frame(System.nanoTime());
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void zakoopt$monitorKey(CallbackInfo ci) {
		MonitorScreen.pollKey();
	}
}
