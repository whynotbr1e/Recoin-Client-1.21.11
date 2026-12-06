package celestial.mixin;

import celestial.CelestialClient;
import celestial.event.Events;
import celestial.modules.player.PlayerModules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    private int jumpingCooldown;

    @Inject(method = "jump", at = @At("HEAD"))
    private void celestial$onJump(CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        if ((Object) this == MinecraftClient.getInstance().player) {
            LivingEntity self = (LivingEntity) (Object) this;
            CelestialClient.INSTANCE.eventBus.post(new Events.Jump(self.yaw));
        }
    }

    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void celestial$noJumpDelay(CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        if ((Object) this == MinecraftClient.getInstance().player) {
            PlayerModules.NoDelay nd = CelestialClient.INSTANCE.moduleManager.get(PlayerModules.NoDelay.class);
            if (nd != null && nd.isEnabled() && nd.jump.is()) {
                this.jumpingCooldown = 0;
            }
        }
    }
}
