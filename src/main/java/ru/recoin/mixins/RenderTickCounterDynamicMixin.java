package ru.recoin.mixins;

import it.unimi.dsi.fastutil.floats.FloatUnaryOperator;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ru.recoin.implement.features.modules.movement.Timer;

@Mixin(RenderTickCounter.Dynamic.class)
public class RenderTickCounterDynamicMixin {
    @Redirect(method = "beginRenderTick(J)I",
            at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/floats/FloatUnaryOperator;apply(F)F"))
    private float recoin$timerRate(FloatUnaryOperator operator, float baseTickTime) {
        float elytraRate = ru.recoin.implement.features.modules.movement.GrimGlide.getTimerRate();
        float rate = elytraRate != 1.0F ? elytraRate : Timer.getRate();
        ru.recoin.implement.features.modules.movement.Speed speed = ru.recoin.implement.features.modules.movement.Speed.getInstance();
        if (speed != null && speed.isGrim72Mode()) rate = speed.getGrim72TimerRate();
        else if (speed != null && speed.getModeTimerRate() != 1.0F) rate = speed.getModeTimerRate();
        float longJumpRate = ru.recoin.implement.features.modules.movement.LongJump.getTimerRate();
        if (longJumpRate != 1.0F) rate = longJumpRate;
        float noFallRate = ru.recoin.implement.features.modules.movement.NoFall.getTimerRate();
        if (noFallRate != 1.0F) rate = noFallRate;
        return operator.apply(baseTickTime) / rate;
    }
}
