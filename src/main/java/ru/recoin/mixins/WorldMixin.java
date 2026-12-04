package ru.recoin.mixins;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.features.modules.render.Atmosphere;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.block.BlockUpdateEvent;

@Mixin(World.class)
public abstract class WorldMixin implements QuickImports {

    @Inject(method = {"getRainGradient", "getThunderGradient"}, at = @At("HEAD"), cancellable = true)
    private void recoin$systemAtmosphereClearWeather(float tickProgress, CallbackInfoReturnable<Float> cir) {
        if (mc.world != (Object) this) return;
        Atmosphere atmosphere = Atmosphere.getInstance();
        if (atmosphere != null && atmosphere.forcesNight()) cir.setReturnValue(0.0F);
    }

    @Inject(method = "updateListeners", at = @At("RETURN"), require = 0)
    private void onBlockChangedHook(
            BlockPos pos,
            BlockState oldState,
            BlockState newState,
            int flags,
            CallbackInfo ci
    ) {
        if (mc.world != (Object) this) {
            return;
        }

        EventManager.callEvent(new BlockUpdateEvent(
                newState,
                pos.toImmutable(),
                BlockUpdateEvent.Type.UPDATE
        ));
    }
}
