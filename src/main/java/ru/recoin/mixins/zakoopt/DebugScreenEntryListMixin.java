package ru.recoin.mixins.zakoopt;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import net.minecraft.client.gui.hud.debug.DebugHudEntryVisibility;
import net.minecraft.client.gui.hud.debug.DebugHudProfile;
import net.minecraft.util.Identifier;

@Mixin(DebugHudProfile.class)
public abstract class DebugScreenEntryListMixin {
	@Shadow
	private Map<Identifier, DebugHudEntryVisibility> visibilityMap;

	@Shadow
	public abstract void updateVisibleEntries();

	@Inject(method = {"readProfileFile", "setProfileType"}, at = @At("RETURN"))
	private void zakoopt$showByDefault(CallbackInfo ci) {
		if (visibilityMap.putIfAbsent(Identifier.of("zakoopt", "status"), DebugHudEntryVisibility.IN_OVERLAY) == null) {
			updateVisibleEntries();
		}
	}
}
