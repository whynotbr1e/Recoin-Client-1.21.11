package ru.recoin.mixins;

import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.session.SharedSession;

@Mixin(targets = "net.minecraft.network.PacketApplyBatcher$Entry")
public abstract class PacketApplyBatcherEntryMixin {
    @Shadow
    @Final
    private PacketListener listener;

    @Shadow
    @Final
    private Packet<?> packet;

    @Inject(method = "apply", at = @At("HEAD"))
    private void recoin$prepareSessionTransition(CallbackInfo ci) {
        SharedSession.beforeApplied(packet, listener);
    }

    @Inject(method = "apply", at = @At("TAIL"))
    private void recoin$mirror(CallbackInfo ci) {
        SharedSession.onApplied(packet, listener);
    }
}
