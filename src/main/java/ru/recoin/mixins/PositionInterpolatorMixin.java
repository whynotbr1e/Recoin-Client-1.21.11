package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.entity.Entity;
import net.minecraft.entity.PositionInterpolator;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.implement.features.modules.combat.BackTrack;

@Mixin(PositionInterpolator.class)
public class PositionInterpolatorMixin {
    @Shadow @Final private Entity entity;

    @ModifyExpressionValue(method = "refreshPositionAndAngles",
            at = @At(value = "FIELD", target = "Lnet/minecraft/entity/PositionInterpolator;lerpDuration:I", ordinal = 1))
    private int recoin$slowPosition(int duration, @Local(argsOnly = true) Vec3d position) {
        if (!entity.getEntityWorld().isClient()) return duration;
        BackTrack module = BackTrack.getInstance();
        return module != null ? module.interpolationTicks(entity, position, duration) : duration;
    }
}
