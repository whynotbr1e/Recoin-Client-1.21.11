package ru.recoin.api.mods.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;

import lombok.experimental.UtilityClass;

import java.lang.reflect.Field;

@UtilityClass
public class LunarMultiDraw {
	private final ClassValue<Field> FIELD = new ClassValue<>() {
		@Override
		protected Field computeValue(Class<?> type) {
			try {
				Field field = type.getDeclaredField("lunar$unroll");
				field.setAccessible(true);
				return field;
			} catch (NoSuchFieldException | RuntimeException e) {
				return null;
			}
		}
	};

	public void keep(Object owner) {
		Field field = Features.LUNAR_MULTIDRAW.on ? FIELD.get(owner.getClass()) : null;
		if (field != null) {
			try {
				field.set(owner, Boolean.FALSE);
			} catch (IllegalAccessException ignored) {
			}
		}
	}
}
