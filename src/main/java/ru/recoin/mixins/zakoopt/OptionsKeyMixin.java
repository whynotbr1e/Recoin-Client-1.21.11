package ru.recoin.mixins.zakoopt;

import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.apache.commons.lang3.ArrayUtils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.ZakoKey;

@Mixin(GameOptions.class)
public class OptionsKeyMixin {
	@Mutable
	@Final
	@Shadow
	public KeyBinding[] allKeys;

	@Inject(method = "load", at = @At("HEAD"))
	private void zakoopt$key(CallbackInfo ci) {
		if (!ArrayUtils.contains(allKeys, ZakoKey.MONITOR)) {
			allKeys = ArrayUtils.add(allKeys, ZakoKey.MONITOR);
		}
	}
}
