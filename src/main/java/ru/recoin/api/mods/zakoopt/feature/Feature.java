package ru.recoin.api.mods.zakoopt.feature;

import lombok.Getter;
import lombok.SneakyThrows;
import lombok.experimental.Accessors;
import ru.recoin.api.mods.zakoopt.MixinPlugin;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

@Getter
@Accessors(fluent = true)
public abstract class Feature {
	private final FeatureData data = getClass().getAnnotation(FeatureData.class);
	private final String property = "zakoopt." + data.key();
	private final List<Field> settings = Arrays.stream(getClass().getFields()).filter(f -> f.isAnnotationPresent(Setting.class)).toList();
	private final boolean available = data.mixins().length == 0 || Arrays.stream(data.mixins()).anyMatch(MixinPlugin::applies);
	public boolean value = data.enabled();
	public boolean on;
	public volatile boolean broken;

	public String blocked() {
		return null;
	}

	public void refresh() {
		on = flag(value) && blocked() == null && available() && !broken;
	}

	public String key() {
		return data.key();
	}

	protected boolean flag(boolean configured) {
		return flag0(property, configured);
	}

	protected boolean flag(String name, boolean configured) {
		return flag0("zakoopt." + name, configured);
	}

	private boolean flag0(String property, boolean configured) {
		if (!Features.active) {
			return false;
		}
		String p = System.getProperty(property);
		return p == null ? configured : Boolean.parseBoolean(p);
	}

	@SneakyThrows(IllegalAccessException.class)
	public Object get(Field setting) {
		return setting.get(this);
	}

	@SneakyThrows(IllegalAccessException.class)
	public void set(Field setting, Object value) {
		setting.set(this, value);
	}
}
