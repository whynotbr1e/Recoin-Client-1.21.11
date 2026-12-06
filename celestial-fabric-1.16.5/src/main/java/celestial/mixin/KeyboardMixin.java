package celestial.mixin;

import celestial.CelestialClient;
import net.minecraft.client.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public abstract class KeyboardMixin {
    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void celestial$onKey(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (CelestialClient.INSTANCE != null && CelestialClient.INSTANCE.handleKey(key, action, false)) {
            ci.cancel();
        }
    }
}
