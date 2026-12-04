package ru.recoin.api.feature.module;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ModuleProvider {
    List<Module> modules;
    Map<String, Module> nameMap = new HashMap<>();
    Map<Class<?>, Module> classMap = new HashMap<>();

    public ModuleProvider(List<Module> modules) {
        this.modules = modules;
        for (Module module : modules) {
            nameMap.put(module.getName().toLowerCase(), module);
            classMap.put(module.getClass(), module);
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(final String name) {
        if (name == null) return null;
        return (T) nameMap.get(name.toLowerCase());
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(final Class<T> clazz) {
        if (clazz == null) return null;
        Module mod = classMap.get(clazz);
        if (mod != null) {
            return (T) mod;
        }
        for (Module m : modules) {
            if (clazz.isAssignableFrom(m.getClass())) {
                classMap.put(clazz, m);
                return (T) m;
            }
        }
        return null;
    }
}
