package ru.recoin.api.mods.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;
import lombok.experimental.UtilityClass;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;

@UtilityClass
public class Turns {
	private final Quaternionf TURN = new Quaternionf();

	public Quaternionf degrees(RotationAxis axis, float degrees) {
		if (!Features.FEWER_ALLOCATIONS.on) {
			return null;
		}
		float radians = degrees * MathHelper.RADIANS_PER_DEGREE;
		if (axis == RotationAxis.POSITIVE_Y) {
			return TURN.rotationY(radians);
		}
		if (axis == RotationAxis.POSITIVE_X) {
			return TURN.rotationX(radians);
		}
		if (axis == RotationAxis.POSITIVE_Z) {
			return TURN.rotationZ(radians);
		}
		if (axis == RotationAxis.NEGATIVE_Y) {
			return TURN.rotationY(-radians);
		}
		if (axis == RotationAxis.NEGATIVE_X) {
			return TURN.rotationX(-radians);
		}
		if (axis == RotationAxis.NEGATIVE_Z) {
			return TURN.rotationZ(-radians);
		}
		return null;
	}
}
