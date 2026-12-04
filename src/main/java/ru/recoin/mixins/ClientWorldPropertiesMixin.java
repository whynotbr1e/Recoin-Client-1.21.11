package ru.recoin.mixins;

import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.features.modules.render.WorldTweaks;
import ru.recoin.implement.features.modules.render.Atmosphere;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.Properties.class)
public class ClientWorldPropertiesMixin implements QuickImports {

    @Shadow private long timeOfDay;

    @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true)
    private void recoin$systemAtmosphereNight(CallbackInfoReturnable<Long> cir) {
        Atmosphere atmosphere = Atmosphere.getInstance();
        if (atmosphere != null && atmosphere.forcesNight()) cir.setReturnValue(18000L);
    }

    @Inject(method = "setTimeOfDay", at = @At("HEAD"), cancellable = true)
    public void setTimeOfDayHook(long timeOfDay, CallbackInfo ci) {
        WorldTweaks tweaks = WorldTweaks.getInstance();
        if (tweaks.state && tweaks.modeSetting.isSelected("Time")) {
            this.timeOfDay = tweaks.timeSetting.getInt() * 1000L;
            ci.cancel();
        }
    }
}
