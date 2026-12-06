package celestial.mixin;

import celestial.CelestialClient;
import celestial.event.Events;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
    @Unique
    private float celestial$savedYaw;
    @Unique
    private float celestial$savedPitch;
    @Unique
    private boolean celestial$savedOnGround;
    @Unique
    private boolean celestial$modifiedMotion;

    @Inject(method = "sendMovementPackets", at = @At("HEAD"), cancellable = true)
    private void celestial$onPreMotion(CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
        celestial$savedYaw = self.yaw;
        celestial$savedPitch = self.pitch;
        celestial$savedOnGround = self.isOnGround();

        Events.Motion event = CelestialClient.INSTANCE.eventBus.post(
                new Events.Motion(self.getX(), self.getY(), self.getZ(), self.yaw, self.pitch, self.isOnGround(), true));
        if (event.isCancelled()) {
            ci.cancel();
            return;
        }
        if (event.yaw != self.yaw || event.pitch != self.pitch || event.onGround != self.isOnGround()) {
            self.yaw = event.yaw;
            self.pitch = event.pitch;
            self.setOnGround(event.onGround);
            celestial$modifiedMotion = true;
        } else {
            celestial$modifiedMotion = false;
        }
    }

    @Inject(method = "sendMovementPackets", at = @At("TAIL"))
    private void celestial$onPostMotion(CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
        if (celestial$modifiedMotion) {
            self.yaw = celestial$savedYaw;
            self.pitch = celestial$savedPitch;
            self.setOnGround(celestial$savedOnGround);
            celestial$modifiedMotion = false;
        }
        CelestialClient.INSTANCE.eventBus.post(
                new Events.Motion(self.getX(), self.getY(), self.getZ(), self.yaw, self.pitch, self.isOnGround(), false));
    }

    @Redirect(method = "tickMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;isUsingItem()Z"))
    private boolean celestial$onSlowdown(ClientPlayerEntity self) {
        if (!self.isUsingItem()) return false;
        if (CelestialClient.INSTANCE == null) return true;
        Events.Slowdown event = CelestialClient.INSTANCE.eventBus.post(new Events.Slowdown());
        return !event.isCancelled();
    }

    @Inject(method = "pushOutOfBlocks", at = @At("HEAD"), cancellable = true)
    private void celestial$onPushOutOfBlocks(double x, double z, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        if (CelestialClient.INSTANCE.eventBus.post(new Events.Push(Events.Push.Type.BLOCKS)).isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void celestial$onSendChat(String message, CallbackInfo ci) {
        if (CelestialClient.INSTANCE != null && CelestialClient.INSTANCE.commandManager.handleChat(message)) {
            ci.cancel();
        }
    }
}
