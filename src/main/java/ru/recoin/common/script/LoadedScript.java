package ru.recoin.common.script;

import hex.script.api.Script;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public final class LoadedScript {
    final Script script;
    final String name;
    final ScriptJar jar;
    @Setter(AccessLevel.PACKAGE)
    boolean active;
    boolean failed;
    @Setter(AccessLevel.PACKAGE)
    ScriptModule module;

    LoadedScript(Script script, ScriptJar jar) {
        this.script = script;
        this.jar = jar;
        this.name = nameOf(script);
    }

    void fail() {
        failed = true;
        active = false;
    }

    private static String nameOf(Script script) {
        try {
            String name = script.name();
            return name != null && !name.isEmpty() ? name : "unnamed";
        } catch (Throwable e) {
            return "unnamed";
        }
    }

    public String description() {
        try {
            String description = script.description();
            return description != null && !description.isEmpty() ? description : "Скрипт из папки scripts";
        } catch (Throwable e) {
            return "Скрипт из папки scripts";
        }
    }
}
