package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screen.ingame.StatusEffectsDisplay;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.implement.features.modules.render.FullBright;

import java.util.ArrayList;
import java.util.Collection;

@Mixin(StatusEffectsDisplay.class)
public class StatusEffectsDisplayMixin {

    @ModifyExpressionValue(
            method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getStatusEffects()Ljava/util/Collection;")
    )
    private Collection<StatusEffectInstance> recoin$hideFullBrightNightVision(Collection<StatusEffectInstance> original) {
        FullBright fullBright = FullBright.getInstance();
        if (fullBright == null || !fullBright.isState() || fullBright.isGammaMode()) {
            return original;
        }

        Collection<StatusEffectInstance> filtered = new ArrayList<>(original.size());
        for (StatusEffectInstance instance : original) {
            if (instance.isInfinite() && instance.getEffectType().equals(StatusEffects.NIGHT_VISION)) {
                continue;
            }
            filtered.add(instance);
        }
        return filtered;
    }
}
