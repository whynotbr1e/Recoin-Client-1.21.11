package ru.recoin.common.script;

import hex.script.api.Script;
import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

@UtilityClass
public class ScriptContext {
    private final Map<Script, ScriptJar> OWNERS = new IdentityHashMap<>();
    private final List<ScriptJar> JARS = new ArrayList<>();
    private ScriptJar current;

    public ScriptJar enter(Object owner) {
        ScriptJar previous = current;
        ScriptJar jar = jarOf(owner);
        if (jar != null) current = jar;
        return previous;
    }

    public void leave(ScriptJar previous) {
        current = previous;
    }

    public ScriptJar current() {
        return current;
    }

    public ScriptJar jarOf(Object owner) {
        return owner instanceof Script script ? OWNERS.get(script) : null;
    }

    public ScriptJar resolve(String path) {
        if (current != null && current.hasResource(path)) return current;
        for (ScriptJar jar : JARS) {
            if (jar.hasResource(path)) return jar;
        }
        return current;
    }

    public List<ScriptJar> jars() {
        return JARS;
    }

    void bind(Script script, ScriptJar jar) {
        if (script != null && jar != null) OWNERS.put(script, jar);
    }

    void jars(List<ScriptJar> jars) {
        JARS.clear();
        JARS.addAll(jars);
    }

    void clear() {
        OWNERS.clear();
        for (ScriptJar jar : JARS) jar.clear();
        JARS.clear();
        current = null;
    }
}
