package ru.recoin.mixins;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.recoin.implement.features.modules.render.NoRender;

@Mixin(targets = "net.minecraft.client.gui.hud.InGameHud$HeartType")
public class InGameHudHeartTypeMixin {
    @Redirect(
            method = "fromPlayerState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/player/PlayerEntity;hasStatusEffect(Lnet/minecraft/registry/entry/RegistryEntry;)Z",
                    ordinal = 1
            )
    )
    private static boolean disableWitherHeartType(PlayerEntity player, RegistryEntry<StatusEffect> effect) {
        NoRender noRender = NoRender.getInstance();
        if (noRender.isState() && noRender.modeSetting.isSelected("Wither Hearts") && effect == StatusEffects.WITHER) {
            return false;
        }
        return player.hasStatusEffect(effect);
    }
}
