package celestial.mixin;

import celestial.CelestialClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public abstract class MouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void celestial$onMouseButton(long window, int button, int action, int mods, CallbackInfo ci) {
        if (CelestialClient.INSTANCE != null) {
            CelestialClient.INSTANCE.handleKey(button, action, true);
        }
    }
}
