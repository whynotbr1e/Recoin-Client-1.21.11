package ru.recoin.api.mods.zakoopt.entity;

import lombok.experimental.UtilityClass;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.util.math.Direction;

@UtilityClass
public class Quads {
	public Direction direction(BakedQuad q) {
		return q.face();
	}

	public float z(BakedQuad q, int i) {
		return q.getPosition(i).z();
	}
}
