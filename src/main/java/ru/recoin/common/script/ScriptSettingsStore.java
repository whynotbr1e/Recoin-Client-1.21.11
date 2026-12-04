package ru.recoin.common.script;

import hex.script.api.Button;
import hex.script.api.Hotkey;
import hex.script.api.Script;
import hex.script.api.Setting;
import lombok.experimental.UtilityClass;

import java.util.List;

@UtilityClass
public class ScriptSettingsStore {
    public String owner(Object script) {
        return script == null ? "unknown" : ScriptPaths.safeName(script.getClass().getName());
    }

    public List<Setting<?>> settings(Script script) {
        try {
            return script.settings();
        } catch (Throwable e) {
            return List.of();
        }
    }

    public boolean pressHotkeys(Script script, int key) {
        boolean pressed = false;
        for (Setting<?> setting : settings(script)) {
            if (setting instanceof Hotkey hotkey && hotkey.press(key)) pressed = true;
        }
        return pressed;
    }

    public void saveEnabled(Script script, boolean enabled) {
        ScriptStorageFile file = new ScriptStorageFile(owner(script), "settings");
        file.put("#enabled", String.valueOf(enabled));
        file.save();
    }

    public boolean enabled(Script script) {
        return Boolean.parseBoolean(new ScriptStorageFile(owner(script), "settings").get("#enabled"));
    }

    public Setting<?> find(Script script, String name) {
        for (Setting<?> setting : settings(script)) {
            if (setting.id().equalsIgnoreCase(name) || setting.name().equalsIgnoreCase(name)) return setting;
        }
        return null;
    }

    public boolean apply(Setting<?> setting, String raw) {
        if (setting instanceof Button button) {
            button.press();
            return true;
        }
        String before = setting.write();
        quiet(() -> setting.read(raw));
        return !before.equals(setting.write());
    }

    public void save(Script script) {
        List<Setting<?>> settings = settings(script);
        if (settings.isEmpty()) return;
        ScriptStorageFile file = new ScriptStorageFile(owner(script), "settings");
        for (Setting<?> setting : settings) {
            if (!(setting instanceof Button)) quiet(() -> file.put(setting.id(), setting.write()));
        }
        file.save();
    }

    public void load(Script script) {
        List<Setting<?>> settings = settings(script);
        if (settings.isEmpty()) return;
        ScriptStorageFile file = new ScriptStorageFile(owner(script), "settings");
        for (Setting<?> setting : settings) {
            String value = file.get(setting.id());
            if (value != null) quiet(() -> setting.read(value));
        }
    }

    private void quiet(Runnable action) {
        try {
            action.run();
        } catch (Throwable ignored) {
        }
    }
}
