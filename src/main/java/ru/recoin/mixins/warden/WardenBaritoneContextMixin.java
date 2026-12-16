package ru.recoin.mixins.warden;

import baritone.Baritone;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.common.util.warden.navigation.WardenBaritone;

@Mixin(targets = "baritone.utils.player.BaritonePlayerContext", remap = false)
public abstract class WardenBaritoneContextMixin {
    @Shadow @Final private Baritone baritone;

    @Inject(method = "player", at = @At("HEAD"), cancellable = true)
    private void recoin$player(CallbackInfoReturnable<ClientPlayerEntity> callback) {
        WardenBaritone.Context owner = WardenBaritone.owner(baritone);
        if (owner != null) callback.setReturnValue(owner.player);
    }

    @Inject(method = "world", at = @At("HEAD"), cancellable = true)
    private void recoin$world(CallbackInfoReturnable<World> callback) {
        WardenBaritone.Context owner = WardenBaritone.owner(baritone);
        if (owner != null) callback.setReturnValue(owner.world);
    }
}
