package celestial.mixin;

import celestial.CelestialClient;
import celestial.modules.movement.MovementModules;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderTickCounter.class)
public abstract class RenderTickCounterMixin {
    @Shadow
    public float lastFrameDuration;

    @Inject(method = "beginRenderTick", at = @At(value = "FIELD", target = "Lnet/minecraft/client/render/RenderTickCounter;prevTimeMillis:J", shift = At.Shift.AFTER))
    private void celestial$timer(long timeMillis, CallbackInfoReturnable<Integer> cir) {
        if (CelestialClient.INSTANCE == null) return;
        MovementModules.Timer timer = CelestialClient.INSTANCE.moduleManager.get(MovementModules.Timer.class);
        if (timer != null && timer.isEnabled()) {
            this.lastFrameDuration *= timer.getTimerMultiplier();
        }
    }
}
