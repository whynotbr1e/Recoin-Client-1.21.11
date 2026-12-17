package ru.recoin.mixins.warden;

import baritone.Baritone;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.warden.navigation.WardenBaritone;

@Mixin(targets = "baritone.event.GameEventHandler", remap = false)
public abstract class WardenBaritoneEventsMixin {
    @Shadow @Final private Baritone baritone;

    @Inject(method = {"onTick", "onPostTick", "onPlayerUpdate", "onChunkEvent", "onBlockChange",
            "onRenderPass", "onWorldEvent", "onPlayerRotationMove", "onPlayerSprintState",
            "onBlockInteract", "onPlayerDeath", "onSendChatMessage", "onPreTabComplete"},
            at = @At("HEAD"), cancellable = true)
    private void recoin$owner(CallbackInfo callback) {
        if (!WardenBaritone.acceptsEvents(baritone)) callback.cancel();
    }
}
