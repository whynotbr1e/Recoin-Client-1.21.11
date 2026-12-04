package ru.recoin.api.mods.zakoopt.entity;

import lombok.experimental.UtilityClass;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.util.math.Box;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;

@UtilityClass
public class ItemBounds {
	private final Map<Object, Entry> BOUNDS = new IdentityHashMap<>();

	private record Entry(Transformation transform, boolean leftHand, Box bounds) {
	}

	public Box get(Object extents, Transformation transform, boolean leftHand, Supplier<Box> compute) {
		Entry e = BOUNDS.get(extents);
		if (e != null && e.transform == transform && e.leftHand == leftHand) {
			return e.bounds;
		}
		Box bounds = compute.get();
		if (BOUNDS.size() > 4096) {
			BOUNDS.clear();
		}
		BOUNDS.put(extents, new Entry(transform, leftHand, bounds));
		return bounds;
	}
}
