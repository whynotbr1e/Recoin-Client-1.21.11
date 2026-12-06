package celestial.mixin;

import celestial.CelestialClient;
import celestial.event.Events;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "pushAwayFrom", at = @At("HEAD"), cancellable = true)
    private void celestial$onPushEntity(Entity entity, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        if ((Object) this == MinecraftClient.getInstance().player) {
            if (CelestialClient.INSTANCE.eventBus.post(new Events.Push(Events.Push.Type.ENTITIES)).isCancelled()) {
                ci.cancel();
            }
        }
    }
}
