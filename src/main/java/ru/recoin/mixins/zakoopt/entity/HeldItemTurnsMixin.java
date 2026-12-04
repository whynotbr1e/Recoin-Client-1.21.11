package ru.recoin.mixins.zakoopt.entity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.mods.zakoopt.entity.Turns;

@Mixin(HeldItemFeatureRenderer.class)
public class HeldItemTurnsMixin {
	@WrapOperation(method = "renderItem", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/RotationAxis;rotationDegrees(F)Lorg/joml/Quaternionf;"))
	private Quaternionf zakoopt$turn(RotationAxis axis, float degrees, Operation<Quaternionf> original) {
		Quaternionf turn = Turns.degrees(axis, degrees);
		return turn != null ? turn : original.call(axis, degrees);
	}
}
