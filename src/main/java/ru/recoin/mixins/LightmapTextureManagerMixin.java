package ru.recoin.mixins;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.registry.entry.RegistryEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.recoin.implement.features.modules.render.FullBright;

@Mixin(LightmapTextureManager.class)
public class LightmapTextureManagerMixin {

    @ModifyArg(
            method = "update(F)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
                    ordinal = 6),
            index = 0
    )
    private float recoin$applyFullBrightGamma(float original) {
        FullBright fullBright = FullBright.getInstance();
        return fullBright == null ? original : fullBright.resolveGamma(original);
    }

    @Redirect(
            method = "update(F)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getEffectFadeFactor(Lnet/minecraft/registry/entry/RegistryEntry;F)F")
    )
    private float recoin$removeDarkness(ClientPlayerEntity player,
                                         RegistryEntry<StatusEffect> effect, float tickProgress) {
        FullBright fullBright = FullBright.getInstance();
        if (fullBright != null && fullBright.isState() && !fullBright.isGammaMode()) return 0.0F;
        return player.getEffectFadeFactor(effect, tickProgress);
    }
}
