package celestial.mixin;

import celestial.CelestialClient;
import celestial.modules.player.PlayerModules;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
    @Shadow
    private int blockBreakingCooldown;

    @Inject(method = "tick", at = @At("HEAD"))
    private void celestial$fastBreak(CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        PlayerModules.FastBreak fb = CelestialClient.INSTANCE.moduleManager.get(PlayerModules.FastBreak.class);
        if (fb != null && fb.isEnabled() && this.blockBreakingCooldown > fb.delay.getInt()) {
            this.blockBreakingCooldown = fb.delay.getInt();
        }
    }
}
