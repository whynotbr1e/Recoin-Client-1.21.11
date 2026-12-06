package celestial.mixin;

import celestial.CelestialClient;
import celestial.modules.player.PlayerModules;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Shadow
    private int itemUseCooldown;

    @Inject(method = "tick", at = @At("HEAD"))
    private void celestial$noRightClickDelay(CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        PlayerModules.NoDelay nd = CelestialClient.INSTANCE.moduleManager.get(PlayerModules.NoDelay.class);
        if (nd != null && nd.isEnabled() && nd.rightClick.is()) {
            this.itemUseCooldown = 0;
        }
    }
}
