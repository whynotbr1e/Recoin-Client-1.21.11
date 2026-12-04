package ru.recoin.mixins.zakoopt;

import net.minecraft.client.gui.hud.debug.DebugHudEntries;
import net.minecraft.client.gui.hud.debug.DebugHudEntry;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.mods.zakoopt.DebugInfo;

@Mixin(DebugHudEntries.class)
public class DebugScreenEntriesMixin {
	@Shadow
	private static Identifier register(Identifier id, DebugHudEntry entry) {
		throw new AssertionError();
	}

	@Inject(method = "<clinit>", at = @At("RETURN"))
	private static void zakoopt$register(CallbackInfo ci) {
		register(Identifier.of("zakoopt", "status"), (displayer, level, clientChunk, serverChunk) -> DebugInfo.lines().forEach(displayer::addLine));
	}
}
