package ru.recoin.mixins.bot;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.network.packet.s2c.play.BossBarS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.bot.BotSessions;

@Mixin(BossBarHud.class)
public class BotBossBarHudMixin {
    @Inject(method = "handlePacket", at = @At("HEAD"), cancellable = true)
    private void recoin$botBossBar(BossBarS2CPacket packet, CallbackInfo ci) {
        ru.recoin.common.util.warden.navigation.WardenBossBars.handle(packet);
        if (BotSessions.isBackground()) ci.cancel();
    }

    @WrapOperation(method = "handlePacket", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/packet/s2c/play/BossBarS2CPacket;accept(Lnet/minecraft/network/packet/s2c/play/BossBarS2CPacket$Consumer;)V"))
    private void recoin$unknownBossBar(BossBarS2CPacket packet, BossBarS2CPacket.Consumer consumer, Operation<Void> original) {
        try {
            original.call(packet, consumer);
        } catch (NullPointerException ignored) {
        }
    }
}
