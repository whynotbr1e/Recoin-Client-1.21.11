package celestial.mixin;

import celestial.CelestialClient;
import celestial.modules.render.TimeChanger;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class WorldMixin {
    @Inject(method = "getTimeOfDay", at = @At("RETURN"), cancellable = true)
    private void celestial$clientTime(CallbackInfoReturnable<Long> cir) {
        if (!((Object) this instanceof ClientWorld) || CelestialClient.INSTANCE == null) return;
        TimeChanger tc = CelestialClient.INSTANCE.moduleManager.get(TimeChanger.class);
        if (tc == null) return;
        long ticks = tc.getTimeOverride();
        if (ticks >= 0) {
            cir.setReturnValue(cir.getReturnValue() / 24000L * 24000L + ticks);
        }
    }
}
